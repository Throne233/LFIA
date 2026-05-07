package com.example.lfia.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.example.lfia.model.DataPoint;
import com.example.lfia.model.FitParam;

import java.util.List;

public class CurveChartView extends View {

    private List<DataPoint> dataPoints;
    private FitParam fitParam;

    private Paint axisPaint = new Paint();
    private Paint gridPaint = new Paint();
    private Paint dataPointPaint = new Paint();
    private Paint curvePaint = new Paint();
    private Paint labelPaint = new Paint();
    private Paint bgPaint = new Paint();

    private float padding = 80f;
    private double xMin, xMax, yMin, yMax;

    public CurveChartView(Context context) {
        super(context);
        init();
    }

    public CurveChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CurveChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        axisPaint.setColor(Color.WHITE);
        axisPaint.setStrokeWidth(2f);
        axisPaint.setAntiAlias(true);

        gridPaint.setColor(0x30FFFFFF);
        gridPaint.setStrokeWidth(1f);
        gridPaint.setAntiAlias(true);

        dataPointPaint.setColor(Color.RED);
        dataPointPaint.setAntiAlias(true);

        curvePaint.setColor(0xFF4CAF50);
        curvePaint.setStrokeWidth(3f);
        curvePaint.setAntiAlias(true);
        curvePaint.setStyle(Paint.Style.STROKE);

        labelPaint.setColor(0xFFCCCCCC);
        labelPaint.setTextSize(28f);
        labelPaint.setAntiAlias(true);

        bgPaint.setColor(0xFF1A1A2E);
        bgPaint.setStyle(Paint.Style.FILL);
    }

    public void setData(List<DataPoint> points, FitParam fitParam) {
        this.dataPoints = points;
        this.fitParam = fitParam;
        computeRanges();
        invalidate();
    }

    private void computeRanges() {
        if (dataPoints == null || dataPoints.isEmpty()) {
            xMin = 0; xMax = 100; yMin = 0; yMax = 1;
            return;
        }

        xMin = Double.MAX_VALUE;
        xMax = -Double.MAX_VALUE;
        yMin = Double.MAX_VALUE;
        yMax = -Double.MAX_VALUE;

        for (DataPoint dp : dataPoints) {
            if (dp.getConcentration() < xMin) xMin = dp.getConcentration();
            if (dp.getConcentration() > xMax) xMax = dp.getConcentration();
            if (dp.getSignal() < yMin) yMin = dp.getSignal();
            if (dp.getSignal() > yMax) yMax = dp.getSignal();
        }

        double xRange = xMax - xMin;
        double yRange = yMax - yMin;
        if (xRange == 0) xRange = 1;
        if (yRange == 0) yRange = 0.1;

        xMin -= xRange * 0.1;
        xMax += xRange * 0.1;
        yMin -= yRange * 0.1;
        yMax += yRange * 0.1;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);

        float w = getWidth() - padding * 2;
        float h = getHeight() - padding * 2;

        if (w <= 0 || h <= 0) return;

        drawGrid(canvas, w, h);
        drawAxes(canvas, w, h);

        if (fitParam != null) {
            drawCurve(canvas, w, h);
        }

        if (dataPoints != null) {
            drawDataPoints(canvas, w, h);
        }
    }

    private void drawGrid(Canvas canvas, float w, float h) {
        int gridLines = 5;
        for (int i = 0; i <= gridLines; i++) {
            float x = padding + (w * i / gridLines);
            float y = padding + (h * i / gridLines);
            canvas.drawLine(x, padding, x, padding + h, gridPaint);
            canvas.drawLine(padding, y, padding + w, y, gridPaint);
        }
    }

    private void drawAxes(Canvas canvas, float w, float h) {
        canvas.drawLine(padding, padding, padding, padding + h, axisPaint);
        canvas.drawLine(padding, padding + h, padding + w, padding + h, axisPaint);

        int ticks = 5;
        for (int i = 0; i <= ticks; i++) {
            float x = padding + (w * i / ticks);
            double val = xMin + (xMax - xMin) * i / ticks;
            canvas.drawText(formatAxis(val), x - 20, padding + h + 40, labelPaint);

            float y = padding + h - (h * i / ticks);
            double yVal = yMin + (yMax - yMin) * i / ticks;
            canvas.drawText(formatAxis(yVal), padding - 70, y + 10, labelPaint);
        }
    }

    private void drawCurve(Canvas canvas, float w, float h) {
        float prevX = -1, prevY = -1;
        int steps = 200;
        for (int i = 0; i <= steps; i++) {
            double conc = xMin + (xMax - xMin) * i / steps;
            double signal = fitParam.evaluate(conc);

            float sx = padding + (float) ((conc - xMin) / (xMax - xMin)) * w;
            float sy = padding + h - (float) ((signal - yMin) / (yMax - yMin)) * h;

            if (prevX >= 0) {
                canvas.drawLine(prevX, prevY, sx, sy, curvePaint);
            }
            prevX = sx;
            prevY = sy;
        }
    }

    private void drawDataPoints(Canvas canvas, float w, float h) {
        for (DataPoint dp : dataPoints) {
            float sx = padding + (float) ((dp.getConcentration() - xMin) / (xMax - xMin)) * w;
            float sy = padding + h - (float) ((dp.getSignal() - yMin) / (yMax - yMin)) * h;
            canvas.drawCircle(sx, sy, 8f, dataPointPaint);
        }
    }

    private String formatAxis(double val) {
        if (Math.abs(val) >= 1e6) return String.format("%.0fM", val / 1e6);
        if (Math.abs(val) >= 1e3) return String.format("%.0fK", val / 1e3);
        if (Math.abs(val) >= 1) return String.format("%.1f", val);
        return String.format("%.3f", val);
    }
}
