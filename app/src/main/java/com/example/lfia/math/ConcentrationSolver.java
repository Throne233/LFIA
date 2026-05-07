package com.example.lfia.math;

import com.example.lfia.model.FitParam;

public class ConcentrationSolver {

    private static final int MAX_ITERATIONS = 1000;
    private static final double EPSILON = 1e-10;

    public static double solveConcentration(FitParam fitParam, double signal) {
        return solveBisection(fitParam, signal);
    }

    public static double solveBisection(FitParam fitParam, double signal) {
        double xLow = EPSILON;
        double xHigh = findUpperBound(fitParam, signal);

        double yLow = fitParam.evaluate(xLow);
        double yHigh = fitParam.evaluate(xHigh);

        if ((yLow - signal) * (yHigh - signal) > 0) {
            double extendedHigh = xHigh * 1000;
            double yExtHigh = fitParam.evaluate(extendedHigh);
            if ((yLow - signal) * (yExtHigh - signal) <= 0) {
                xHigh = extendedHigh;
            } else {
                return tryInverseBisection(fitParam, signal);
            }
        }

        for (int i = 0; i < MAX_ITERATIONS; i++) {
            double xMid = (xLow + xHigh) / 2.0;
            double yMid = fitParam.evaluate(xMid);

            if (Math.abs(yMid - signal) < EPSILON || (xHigh - xLow) / 2.0 < EPSILON) {
                return xMid;
            }

            if ((yMid - signal) * (fitParam.evaluate(xLow) - signal) < 0) {
                xHigh = xMid;
            } else {
                xLow = xMid;
            }
        }

        return (xLow + xHigh) / 2.0;
    }

    private static double findUpperBound(FitParam fitParam, double signal) {
        double upper = 1e6;
        for (int i = 0; i < 50; i++) {
            double y = fitParam.evaluate(upper);
            if (Math.abs(y - signal) < EPSILON) return upper;
            double yPrev = fitParam.evaluate(upper / 10.0);
            if ((yPrev - signal) * (y - signal) <= 0) return upper;
            upper *= 10;
        }
        return upper;
    }

    private static double tryInverseBisection(FitParam fitParam, double signal) {
        double A = fitParam.getA();
        double B = fitParam.getB();
        double C = fitParam.getC();
        double D = fitParam.getD();

        double denom = signal - D;
        if (denom == 0 || (A - D) == 0) return -1;

        double inner = (A - D) / denom - 1.0;
        if (inner <= 0) return -1;

        double result = C * Math.pow(inner, 1.0 / B);
        return result > 0 ? result : -1;
    }
}
