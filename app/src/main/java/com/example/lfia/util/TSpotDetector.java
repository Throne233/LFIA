package com.example.lfia.util;

import android.graphics.Bitmap;

import java.util.Arrays;

/** Click-seeded segmentation of a darker or redder stain on the membrane. */
public final class TSpotDetector {
    public static final int DEFAULT_EDGE_LEVEL = 0;
    private static final float[] EDGE_LEVELS = {1.55f, 1.24f, 1f, 0.83f, 0.7f};
    public static final int MAX_EDGE_LEVEL = EDGE_LEVELS.length - 1;
    private static final float MIN_CONTRAST = 1.35f;

    private TSpotDetector() {}

    public static Selection findNear(Bitmap bitmap, float tapX, float tapY) {
        int shortSide = Math.min(bitmap.getWidth(), bitmap.getHeight());
        int padding = Math.max(9, Math.round(shortSide * 0.089f));
        int x = (int) tapX;
        int y = (int) tapY;
        int left = Math.max(0, x - padding);
        int top = Math.max(0, y - padding);
        int width = Math.min(bitmap.getWidth(), x + padding + 1) - left;
        int height = Math.min(bitmap.getHeight(), y + padding + 1) - top;
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, left, top, width, height);
        return analyze(pixels, left, top, width, height, x - left, y - top, shortSide);
    }

    static Selection analyze(int[] pixels, int left, int top, int width, int height,
                             int tapX, int tapY, int shortSide) {
        int smallScale = Math.max(4, Math.round(shortSide * 0.014f));
        int largeScale = Math.max(smallScale + 2, Math.round(shortSide * 0.031f));
        int limit = Math.max(6, Math.round(shortSide * 0.054f));
        int seedRange = Math.max(2, Math.round(shortSide * 0.012f));
        int[] gray = new int[pixels.length];
        float[] redness = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int rgb = pixels[i];
            gray[i] = ImageUtils.toGray(rgb);
            redness[i] = ((rgb >> 16) & 255) - 0.5f * (((rgb >> 8) & 255) + (rgb & 255));
        }
        int smoothRadius = shortSide >= 900 ? 2 : 1;
        float[] smoothGray = boxMean(gray, width, height, smoothRadius);
        float[] smoothRedness = boxMean(redness, width, height, smoothRadius);
        float[] response = new float[pixels.length];
        int x0 = Math.max(0, tapX - limit);
        int x1 = Math.min(width - 1, tapX + limit);
        int y0 = Math.max(0, tapY - limit);
        int y1 = Math.min(height - 1, tapY + limit);
        float[] surrounding = new float[(x1 - x0 + 1) * (y1 - y0 + 1)];
        int surroundingCount = 0;
        int seed = -1;
        float bestSeedScore = 0f;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int index = y * width + x;
                float near = contrast(smoothGray, smoothRedness, width, height, x, y, smallScale);
                float far = contrast(smoothGray, smoothRedness, width, height, x, y, largeScale);
                response[index] = Math.max(near, far);
                int dx = x - tapX;
                int dy = y - tapY;
                int distanceSquared = dx * dx + dy * dy;
                if (distanceSquared <= seedRange * seedRange) {
                    // Prefer a coherent seed close to the finger, even beside a much darker mark.
                    float score = response[index] / (1f + 2f * distanceSquared / (seedRange * seedRange));
                    if (score > bestSeedScore) {
                        bestSeedScore = score;
                        seed = index;
                    }
                } else if (Math.max(Math.abs(dx), Math.abs(dy)) >= limit * 0.65f) {
                    surrounding[surroundingCount++] = response[index];
                }
            }
        }
        if (seed < 0) return null;
        Arrays.sort(surrounding, 0, surroundingCount);
        float noise = surroundingCount == 0 ? 0f : Math.max(0, surrounding[surroundingCount / 2]);
        float peak = response[seed];
        float minimumEdge = Math.max(MIN_CONTRAST, noise + 0.9f);
        if (peak < Math.max(2.5f, noise + 2f)) return null;
        return new Selection(left, top, width, height, x0, y0, x1, y1,
                gray, response, seed, minimumEdge, tapX, tapY, Math.max(3, seedRange));
    }

    private static float contrast(float[] gray, float[] red, int width, int height,
                                  int x, int y, int distance) {
        int diagonal = Math.round(0.7071f * distance);
        int center = y * width + x;
        float darkest = Float.POSITIVE_INFINITY;
        float secondDarkest = Float.POSITIVE_INFINITY;
        float leastRed = Float.POSITIVE_INFINITY;
        float secondLeastRed = Float.POSITIVE_INFINITY;
        // Opposite pairs cancel a lighting gradient. Favor the weakest contrast so that
        // the light background on either side of the strip does not make the strip a stain.
        for (int axis = 0; axis < 4; axis++) {
            int dx = axis == 0 ? distance : axis == 2 ? 0 : diagonal;
            int dy = axis == 0 ? 0 : axis == 2 ? distance : axis == 1 ? diagonal : -diagonal;
            int a = clamp(y - dy, height) * width + clamp(x - dx, width);
            int b = clamp(y + dy, height) * width + clamp(x + dx, width);
            float dark = (gray[a] + gray[b]) * 0.5f - gray[center];
            float reddish = red[center] - (red[a] + red[b]) * 0.5f;
            secondDarkest = Math.min(secondDarkest, Math.max(darkest, dark));
            darkest = Math.min(darkest, dark);
            secondLeastRed = Math.min(secondLeastRed, Math.max(leastRed, reddish));
            leastRed = Math.min(leastRed, reddish);
        }
        float darkness = 0.7f * darkest + 0.3f * secondDarkest;
        float redContrast = 0.7f * leastRed + 0.3f * secondLeastRed;
        return Math.max(redContrast, 0.72f * darkness + 0.28f * Math.max(0, redContrast));
    }

    private static int clamp(int coordinate, int length) {
        return Math.max(0, Math.min(length - 1, coordinate));
    }

    private static float[] boxMean(int[] input, int width, int height, int radius) {
        float[] samples = new float[input.length];
        for (int i = 0; i < input.length; i++) samples[i] = input[i];
        return boxMean(samples, width, height, radius);
    }

    private static float[] boxMean(float[] input, int width, int height, int radius) {
        float[] output = new float[input.length];
        for (int y = 0; y < height; y++) {
            int top = Math.max(0, y - radius);
            int bottom = Math.min(height - 1, y + radius);
            for (int x = 0; x < width; x++) {
                int left = Math.max(0, x - radius);
                int right = Math.min(width - 1, x + radius);
                float sum = 0f;
                for (int row = top; row <= bottom; row++) {
                    for (int col = left; col <= right; col++) sum += input[row * width + col];
                }
                output[y * width + x] = sum / ((right - left + 1) * (bottom - top + 1));
            }
        }
        return output;
    }

    public static final class Selection {
        private final int left, top, width, height;
        private final int x0, y0, x1, y1;
        private final int[] gray;
        private final float[] contrast;
        private final int seed;
        private final float minimumEdge;
        private final int tapX, tapY, maxCenterOffset;

        private Selection(int left, int top, int width, int height, int x0, int y0, int x1, int y1,
                          int[] gray, float[] contrast, int seed, float minimumEdge,
                          int tapX, int tapY, int maxCenterOffset) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.gray = gray;
            this.contrast = contrast;
            this.seed = seed;
            this.minimumEdge = minimumEdge;
            this.tapX = tapX;
            this.tapY = tapY;
            this.maxCenterOffset = maxCenterOffset;
        }

        public Mask trace(int edgeLevel) {
            float peak = contrast[seed];
            float core = Math.max(minimumEdge, 0.55f * peak);
            float edge = Math.min(core, Math.max(0.8f * minimumEdge,
                    Math.max(minimumEdge, 0.36f * peak) * EDGE_LEVELS[edgeLevel]));
            boolean[] included = new boolean[gray.length];
            int[] queue = new int[gray.length];
            int end = 1;
            queue[0] = seed;
            included[seed] = true;
            int coreCount = 0;
            long sum = 0;
            long sumX = 0;
            long sumY = 0;
            for (int start = 0; start < end; start++) {
                int index = queue[start];
                int x = index % width;
                int y = index / width;
                // The edge of the search window is not evidence of a stain boundary.
                if (x == x0 || x == x1 || y == y0 || y == y1) return null;
                if (contrast[index] >= core) coreCount++;
                sum += gray[index];
                sumX += x;
                sumY += y;
                end = visit(index - 1, edge, included, queue, end);
                end = visit(index + 1, edge, included, queue, end);
                end = visit(index - width, edge, included, queue, end);
                end = visit(index + width, edge, included, queue, end);
            }
            if (end < 6 || coreCount < 4 || end > (x1 - x0 + 1) * (y1 - y0 + 1) * 0.45f) {
                return null;
            }
            // Stop a neighboring shadow from pulling a connected region away from the tap.
            if (Math.hypot((double) sumX / end - tapX, (double) sumY / end - tapY) > maxCenterOffset) {
                return null;
            }
            return new Mask(left, top, width, height, included, end, (double) sum / end);
        }

        private int visit(int index, float edge, boolean[] included, int[] queue, int end) {
            if (!included[index] && contrast[index] >= edge) {
                included[index] = true;
                queue[end++] = index;
            }
            return end;
        }
    }

    public static final class Mask {
        public final int left, top, width, height, pixelCount;
        public final double meanGray;
        private final boolean[] included;

        private Mask(int left, int top, int width, int height, boolean[] included,
                     int pixelCount, double meanGray) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            this.included = included;
            this.pixelCount = pixelCount;
            this.meanGray = meanGray;
        }

        public boolean contains(int x, int y) {
            return x >= 0 && x < width && y >= 0 && y < height && included[y * width + x];
        }
    }
}
