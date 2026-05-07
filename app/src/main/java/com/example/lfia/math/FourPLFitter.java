package com.example.lfia.math;

import com.example.lfia.model.DataPoint;
import com.example.lfia.model.FitParam;

import java.util.List;

public class FourPLFitter {

    private static final int MAX_ITERATIONS = 10000;
    private static final double TOLERANCE = 1e-12;
    private static final double LAMBDA_INIT = 0.01;
    private static final double LAMBDA_FACTOR = 10.0;

    public static FitParam fit(List<DataPoint> dataPoints) {
        if (dataPoints == null || dataPoints.size() < 4) {
            return null;
        }

        int n = dataPoints.size();
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = dataPoints.get(i).getConcentration();
            y[i] = dataPoints.get(i).getSignal();
        }

        double minSignal = Double.MAX_VALUE;
        double maxSignal = -Double.MAX_VALUE;
        for (double v : y) {
            if (v < minSignal) minSignal = v;
            if (v > maxSignal) maxSignal = v;
        }

        double[] params = {maxSignal, 1.0, medianConcentration(x), minSignal};

        double lambda = LAMBDA_INIT;
        double prevError = computeError(x, y, params);

        for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
            double[][] J = computeJacobian(x, params);
            double[] residuals = computeResiduals(x, y, params);

            double[][] JtJ = multiplyMatrixTransposeMatrix(J);
            double[] JtR = multiplyMatrixTransposeVector(J, residuals);

            double[][] dampedJtJ = new double[4][4];
            for (int i = 0; i < 4; i++) {
                for (int j = 0; j < 4; j++) {
                    dampedJtJ[i][j] = JtJ[i][j];
                }
                dampedJtJ[i][i] *= (1.0 + lambda);
            }

            double[] delta = solveLinearSystem(dampedJtJ, JtR);
            if (delta == null) {
                lambda *= LAMBDA_FACTOR;
                continue;
            }

            double[] newParams = new double[4];
            for (int i = 0; i < 4; i++) {
                newParams[i] = params[i] - delta[i];
            }

            if (newParams[2] <= 0) {
                lambda *= LAMBDA_FACTOR;
                continue;
            }

            double newError = computeError(x, y, newParams);

            if (newError < prevError) {
                params = newParams;
                lambda /= LAMBDA_FACTOR;
                if (lambda < 1e-15) lambda = 1e-15;
                prevError = newError;
            } else {
                lambda *= LAMBDA_FACTOR;
                if (lambda > 1e10) break;
            }

            if (Math.abs(prevError) < TOLERANCE) break;
        }

        double r2 = computeR2(x, y, params);

        long markerId = dataPoints.get(0).getMarkerId();
        return new FitParam(markerId, params[0], params[1], params[2], params[3], r2);
    }

    private static double medianConcentration(double[] x) {
        double[] sorted = x.clone();
        java.util.Arrays.sort(sorted);
        int mid = sorted.length / 2;
        return sorted.length % 2 != 0 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2.0;
    }

    public static double evaluate(double[] params, double x) {
        if (params[2] == 0) return params[3];
        return (params[0] - params[3]) / (1.0 + Math.pow(x / params[2], params[1])) + params[3];
    }

    private static double[] computeResiduals(double[] x, double[] y, double[] params) {
        double[] residuals = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            residuals[i] = evaluate(params, x[i]) - y[i];
        }
        return residuals;
    }

    private static double computeError(double[] x, double[] y, double[] params) {
        double[] r = computeResiduals(x, y, params);
        double sum = 0;
        for (double v : r) sum += v * v;
        return sum;
    }

    private static double[][] computeJacobian(double[] x, double[] params) {
        double A = params[0], B = params[1], C = params[2], D = params[3];
        double[][] J = new double[x.length][4];

        for (int i = 0; i < x.length; i++) {
            double ratio = x[i] / C;
            double ratioB = Math.pow(Math.max(ratio, 1e-30), B);
            double denom = 1.0 + ratioB;

            J[i][0] = 1.0 / denom;

            if (Math.abs(ratio) > 1e-30) {
                double dR = -(A - D) * ratioB * Math.log(Math.max(ratio, 1e-30)) / (denom * denom);
                J[i][1] = dR;
            } else {
                J[i][1] = 0;
            }

            if (C != 0) {
                double dC = (A - D) * B * ratioB / (C * denom * denom);
                J[i][2] = dC;
            } else {
                J[i][2] = 0;
            }

            J[i][3] = 1.0 - 1.0 / denom;
        }
        return J;
    }

    private static double[][] multiplyMatrixTransposeMatrix(double[][] J) {
        int n = J.length;
        int m = J[0].length;
        double[][] result = new double[m][m];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                double sum = 0;
                for (int k = 0; k < n; k++) {
                    sum += J[k][i] * J[k][j];
                }
                result[i][j] = sum;
            }
        }
        return result;
    }

    private static double[] multiplyMatrixTransposeVector(double[][] J, double[] v) {
        int n = J.length;
        int m = J[0].length;
        double[] result = new double[m];
        for (int i = 0; i < m; i++) {
            double sum = 0;
            for (int k = 0; k < n; k++) {
                sum += J[k][i] * v[k];
            }
            result[i] = sum;
        }
        return result;
    }

    private static double[] solveLinearSystem(double[][] A, double[] b) {
        int n = b.length;
        double[][] aug = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(A[i], 0, aug[i], 0, n);
            aug[i][n] = b[i];
        }

        for (int col = 0; col < n; col++) {
            int maxRow = col;
            for (int row = col + 1; row < n; row++) {
                if (Math.abs(aug[row][col]) > Math.abs(aug[maxRow][col])) {
                    maxRow = row;
                }
            }
            double[] temp = aug[col];
            aug[col] = aug[maxRow];
            aug[maxRow] = temp;

            if (Math.abs(aug[col][col]) < 1e-30) return null;

            for (int row = col + 1; row < n; row++) {
                double factor = aug[row][col] / aug[col][col];
                for (int j = col; j <= n; j++) {
                    aug[row][j] -= factor * aug[col][j];
                }
            }
        }

        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            x[i] = aug[i][n];
            for (int j = i + 1; j < n; j++) {
                x[i] -= aug[i][j] * x[j];
            }
            x[i] /= aug[i][i];
        }
        return x;
    }

    private static double computeR2(double[] x, double[] y, double[] params) {
        double meanY = 0;
        for (double v : y) meanY += v;
        meanY /= y.length;

        double ssTot = 0, ssRes = 0;
        for (int i = 0; i < y.length; i++) {
            double predicted = evaluate(params, x[i]);
            ssRes += (y[i] - predicted) * (y[i] - predicted);
            ssTot += (y[i] - meanY) * (y[i] - meanY);
        }

        if (ssTot == 0) return 1.0;
        return 1.0 - ssRes / ssTot;
    }
}
