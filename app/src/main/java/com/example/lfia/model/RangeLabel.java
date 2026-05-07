package com.example.lfia.model;

public class RangeLabel {
    private long id;
    private long markerId;
    private double min;
    private double max;
    private String label;

    public RangeLabel() {}

    public RangeLabel(long markerId, double min, double max, String label) {
        this.markerId = markerId;
        this.min = min;
        this.max = max;
        this.label = label;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getMarkerId() { return markerId; }
    public void setMarkerId(long markerId) { this.markerId = markerId; }
    public double getMin() { return min; }
    public void setMin(double min) { this.min = min; }
    public double getMax() { return max; }
    public void setMax(double max) { this.max = max; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public boolean contains(double concentration) {
        return concentration >= min && concentration <= max;
    }
}
