package com.example.lfia.util;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;

public class ImageUtils {

    public static double computeMeanGray(Bitmap bitmap, Rect roi) {
        if (bitmap == null || roi == null) return 0;

        int left = Math.max(0, roi.left);
        int top = Math.max(0, roi.top);
        int right = Math.min(bitmap.getWidth(), roi.right);
        int bottom = Math.min(bitmap.getHeight(), roi.bottom);

        if (left >= right || top >= bottom) return 0;

        long sum = 0;
        int count = 0;

        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                sum += toGray(bitmap.getPixel(x, y));
                count++;
            }
        }

        return count > 0 ? (double) sum / count : 0;
    }

    public static double computeCircleMeanGray(Bitmap bitmap, RectF circle) {
        if (bitmap == null || circle == null || circle.isEmpty()) return 0;

        float centerX = circle.centerX();
        float centerY = circle.centerY();
        float radius = circle.width() / 2f;
        float radiusSquared = radius * radius;
        int left = Math.max(0, (int) Math.floor(circle.left));
        int top = Math.max(0, (int) Math.floor(circle.top));
        int right = Math.min(bitmap.getWidth(), (int) Math.ceil(circle.right));
        int bottom = Math.min(bitmap.getHeight(), (int) Math.ceil(circle.bottom));
        long sum = 0;
        int count = 0;
        for (int y = top; y < bottom; y++) {
            float dy = y + 0.5f - centerY;
            for (int x = left; x < right; x++) {
                float dx = x + 0.5f - centerX;
                if (dx * dx + dy * dy <= radiusSquared) {
                    sum += toGray(bitmap.getPixel(x, y));
                    count++;
                }
            }
        }
        return count > 0 ? (double) sum / count : 0;
    }

    static int toGray(int pixel) {
        int r = (pixel >> 16) & 0xFF;
        int g = (pixel >> 8) & 0xFF;
        int b = pixel & 0xFF;
        return (int) (0.299 * r + 0.587 * g + 0.114 * b);
    }

    public static double computeIntensity(double meanGray) {
        return 255.0 - meanGray;
    }

    public static double computeSignal(double tGray, double cGray) {
        double iT = computeIntensity(tGray);
        double iC = computeIntensity(cGray);
        if (iC == 0) return 0;
        return iT / iC;
    }
}
