package com.example.lfia.model;

public class DataPoint {
    private long id;
    private long markerId;
    private double concentration;
    private double signal;
    private String imagePath;
    private String tRoiRect;
    private String cRoiRect;

    public DataPoint() {}

    public DataPoint(long markerId, double concentration, double signal) {
        this.markerId = markerId;
        this.concentration = concentration;
        this.signal = signal;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getMarkerId() { return markerId; }
    public void setMarkerId(long markerId) { this.markerId = markerId; }
    public double getConcentration() { return concentration; }
    public void setConcentration(double concentration) { this.concentration = concentration; }
    public double getSignal() { return signal; }
    public void setSignal(double signal) { this.signal = signal; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getTRoiRect() { return tRoiRect; }
    public void setTRoiRect(String tRoiRect) { this.tRoiRect = tRoiRect; }
    public String getCRoiRect() { return cRoiRect; }
    public void setCRoiRect(String cRoiRect) { this.cRoiRect = cRoiRect; }
}
