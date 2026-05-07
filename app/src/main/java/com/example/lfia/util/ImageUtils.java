package com.example.lfia.util;

import android.graphics.Bitmap;
import android.graphics.Rect;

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
                int pixel = bitmap.getPixel(x, y);
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;
                int gray = (int) (0.299 * r + 0.587 * g + 0.114 * b);
                sum += gray;
                count++;
            }
        }

        return count > 0 ? (double) sum / count : 0;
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
