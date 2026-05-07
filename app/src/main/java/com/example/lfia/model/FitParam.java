package com.example.lfia.model;

public class FitParam {
    private long markerId;
    private double A;
    private double B;
    private double C;
    private double D;
    private double R2;

    public FitParam() {}

    public FitParam(long markerId, double A, double B, double C, double D, double R2) {
        this.markerId = markerId;
        this.A = A;
        this.B = B;
        this.C = C;
        this.D = D;
        this.R2 = R2;
    }

    public long getMarkerId() { return markerId; }
    public void setMarkerId(long markerId) { this.markerId = markerId; }
    public double getA() { return A; }
    public void setA(double A) { this.A = A; }
    public double getB() { return B; }
    public void setB(double B) { this.B = B; }
    public double getC() { return C; }
    public void setC(double C) { this.C = C; }
    public double getD() { return D; }
    public void setD(double D) { this.D = D; }
    public double getR2() { return R2; }
    public void setR2(double R2) { this.R2 = R2; }

    public double evaluate(double x) {
        double denominator = 1.0 + Math.pow(x / C, B);
        if (denominator == 0) return D;
        return (A - D) / denominator + D;
    }

    @Override
    public String toString() {
        return String.format("Signal = (%.4f - %.4f) / (1 + (x/%.4f)^%.4f) + %.4f\nR² = %.6f",
                A, D, C, B, D, R2);
    }
}
