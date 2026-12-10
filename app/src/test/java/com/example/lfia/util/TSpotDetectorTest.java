package com.example.lfia.util;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TSpotDetectorTest {
    private static final int SIDE = 151;
    private static final int CENTER = SIDE / 2;
    private static final int IMAGE_SHORT_SIDE = 1000;

    @Test
    public void faintStainPreservesIrregularOutlineAndUsesItsOriginalPixels() {
        assertIrregularMask(8, 1);
    }

    @Test
    public void rednessCanRevealAStainWithLittleGrayContrast() {
        assertIrregularMask(0, 5);
    }

    @Test
    public void emptyMembraneAndStripeDoNotProduceASpot() {
        int[] blank = membrane(false, 0, 0);
        int[] stripe = membrane(true, 60, 0);
        assertNull(analyze(blank));
        TSpotDetector.Selection stripeSelection = analyze(stripe);
        if (stripeSelection != null) {
            for (int level = 0; level <= TSpotDetector.MAX_EDGE_LEVEL; level++) {
                assertNull(stripeSelection.trace(level));
            }
        }
    }

    private static void assertIrregularMask(int darkness, int redness) {
        int[] pixels = membrane(false, darkness, redness);
        TSpotDetector.Selection selection = analyze(pixels);
        assertNotNull(selection);
        TSpotDetector.Mask mask = selection.trace(TSpotDetector.DEFAULT_EDGE_LEVEL);
        assertNotNull(mask);

        int overlap = 0;
        int union = 0;
        int count = 0;
        long graySum = 0;
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                boolean selected = mask.contains(x, y);
                boolean expected = inStain(x, y);
                if (selected && expected) overlap++;
                if (selected || expected) union++;
                if (selected) {
                    graySum += ImageUtils.toGray(pixels[y * SIDE + x]);
                    count++;
                }
            }
        }
        assertTrue((double) overlap / union > 0.8);
        assertEquals(count, mask.pixelCount);
        assertEquals((double) graySum / count, mask.meanGray, 0.0);

        TSpotDetector.Mask tight = selection.trace(0);
        TSpotDetector.Mask wide = selection.trace(TSpotDetector.MAX_EDGE_LEVEL);
        assertNotNull(tight);
        assertNotNull(wide);
        assertTrue(tight.pixelCount <= mask.pixelCount);
        assertTrue(wide.pixelCount >= mask.pixelCount);
    }

    private static TSpotDetector.Selection analyze(int[] pixels) {
        return TSpotDetector.analyze(pixels, 50, 80, SIDE, SIDE,
                CENTER + 1, CENTER + 1, IMAGE_SHORT_SIDE);
    }

    private static int[] membrane(boolean stripe, int darkness, int redness) {
        int[] pixels = new int[SIDE * SIDE];
        Random random = new Random(12);
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                int base = 218 + x / 45 + y / 35 + random.nextInt(3) - 1;
                boolean stained = stripe ? Math.abs(x - CENTER) < 5 : inStain(x, y);
                int red = base + (stained ? redness : 0);
                int greenBlue = base - (stained ? darkness : 0);
                pixels[y * SIDE + x] = (red << 16) | (greenBlue << 8) | greenBlue;
            }
        }
        return pixels;
    }

    private static boolean inStain(int x, int y) {
        double dx = x - CENTER;
        double dy = y - CENTER;
        boolean oval = dx * dx / 360 + dy * dy / 112 < 1;
        boolean tail = Math.abs(dy - 0.45 * dx) < 3.5 && dx >= 1 && dx < 23;
        boolean notch = (dx + 6) * (dx + 6) + (dy - 10) * (dy - 10) <= 46;
        return (oval || tail) && !notch;
    }
}
