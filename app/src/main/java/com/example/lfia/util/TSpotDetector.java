package com.example.lfia.util;

import android.graphics.Bitmap;
import android.graphics.RectF;

/** Finds a locally darker, approximately round area near a user-selected point. */
public final class TSpotDetector {
    private static final float DIAGONAL = 0.70710677f;
    private static final float[] DIRECTION_X = {1, DIAGONAL, 0, -DIAGONAL, -1, -DIAGONAL, 0, DIAGONAL};
    private static final float[] DIRECTION_Y = {0, DIAGONAL, 1, DIAGONAL, 0, -DIAGONAL, -1, -DIAGONAL};
    private static final float BACKGROUND_DISTANCE = 1.4f;
    private static final float MIN_SCORE = 3f;

    private TSpotDetector() {}

    public static final class Result {
        public final RectF circle;
        public final boolean detected;

        private Result(float x, float y, float radius, boolean detected) {
            circle = new RectF(x - radius, y - radius, x + radius, y + radius);
            this.detected = detected;
        }
    }

    public static Result findNear(Bitmap bitmap, float tapX, float tapY) {
        int shortSide = Math.min(bitmap.getWidth(), bitmap.getHeight());
        int minRadius = Math.max(2, Math.round(shortSide * 0.006f));
        // Keep the search local so a weak spot cannot pull the selection to a nearby strip feature.
        int maxRadius = Math.max(minRadius, Math.round(shortSide * 0.035f));
        int searchRadius = Math.max(4, Math.round(shortSide * 0.018f));
        int extent = searchRadius + (int) Math.ceil(maxRadius * BACKGROUND_DISTANCE) + 1;
        int left = Math.max(0, (int) tapX - extent);
        int top = Math.max(0, (int) tapY - extent);
        int right = Math.min(bitmap.getWidth(), (int) tapX + extent + 1);
        int bottom = Math.min(bitmap.getHeight(), (int) tapY + extent + 1);
        int width = right - left;
        int height = bottom - top;
        int[] gray = new int[width * height];
        bitmap.getPixels(gray, 0, width, left, top, width, height);
        for (int i = 0; i < gray.length; i++) {
            gray[i] = ImageUtils.toGray(gray[i]);
        }

        int localTapX = (int) tapX - left;
        int localTapY = (int) tapY - top;
        int step = Math.max(1, searchRadius / 16);
        float bestScore = MIN_SCORE;
        Result best = null;
        for (int radius = minRadius; ; radius = Math.min(maxRadius,
                radius + Math.max(1, Math.round(radius * 0.12f)))) {
            int margin = (int) Math.ceil(radius * BACKGROUND_DISTANCE);
            float sizePenalty = 3f * radius * radius / (maxRadius * maxRadius);
            for (int dy = -(searchRadius / step) * step; dy <= searchRadius; dy += step) {
                for (int dx = -(searchRadius / step) * step; dx <= searchRadius; dx += step) {
                    float distance = (float) Math.hypot(dx, dy);
                    int x = localTapX + dx;
                    int y = localTapY + dy;
                    if (distance > Math.min(searchRadius, Math.max(3f, 0.6f * radius))
                            || x < margin || x >= width - margin || y < margin || y >= height - margin) {
                        continue;
                    }
                    float distancePenalty = 4f * distance / Math.min(searchRadius, radius);
                    float score = roundContrast(gray, width, x, y, radius) - sizePenalty - distancePenalty;
                    if (score > bestScore) {
                        bestScore = score;
                        best = new Result(left + x + 0.5f, top + y + 0.5f, radius, true);
                    }
                }
            }
            if (radius == maxRadius) break;
        }

        // At the upper scale boundary the search has not reliably estimated the spot radius.
        if (best != null && best.circle.width() / 2f < maxRadius) return best;
        float radius = Math.min(shortSide / 2f, Math.max(2f, shortSide * 0.012f));
        float x = Math.max(radius, Math.min(tapX, bitmap.getWidth() - radius));
        float y = Math.max(radius, Math.min(tapY, bitmap.getHeight() - radius));
        return new Result(x, y, radius, false);
    }

    private static float roundContrast(int[] gray, int width, int x, int y, int radius) {
        float sum = 0;
        float rimSum = 0;
        float backgroundSum = 0;
        int brighterRimDirections = 0;
        float weakestDirection = Float.POSITIVE_INFINITY;
        float secondWeakestDirection = Float.POSITIVE_INFINITY;
        for (int i = 0; i < DIRECTION_X.length; i++) {
            float dx = DIRECTION_X[i] * radius;
            float dy = DIRECTION_Y[i] * radius;
            int innerRim = sample(gray, width, x, y, dx, dy, 0.9f);
            int outerRim = sample(gray, width, x, y, dx, dy, 1.1f);
            float inside = (sample(gray, width, x, y, dx, dy, 0.5f) + innerRim) / 2f;
            float outside = (outerRim + sample(gray, width, x, y, dx, dy, BACKGROUND_DISTANCE)) / 2f;
            float contrast = outside - inside;
            sum += contrast;
            backgroundSum += outside;
            rimSum += outerRim - innerRim;
            if (outerRim - innerRim >= 2) brighterRimDirections++;
            if (contrast < weakestDirection) {
                secondWeakestDirection = weakestDirection;
                weakestDirection = contrast;
            } else {
                secondWeakestDirection = Math.min(secondWeakestDirection, contrast);
            }
        }
        // A stripe stays dark in two opposite directions. Tolerate one uneven sector of a spot.
        if (secondWeakestDirection < 2f || brighterRimDirections < 6
                || backgroundSum / DIRECTION_X.length - gray[y * width + x] < MIN_SCORE) return 0f;
        return 0.35f * sum / DIRECTION_X.length + 0.45f * secondWeakestDirection
                + 0.2f * rimSum / DIRECTION_X.length;
    }

    private static int sample(int[] gray, int width, int x, int y, float dx, float dy, float distance) {
        return gray[(y + Math.round(dy * distance)) * width + x + Math.round(dx * distance)];
    }
}
