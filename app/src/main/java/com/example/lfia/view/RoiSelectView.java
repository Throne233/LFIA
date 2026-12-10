package com.example.lfia.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.lfia.R;
import com.example.lfia.util.TSpotDetector;

public class RoiSelectView extends View {

    public enum RoiMode {
        NONE, T_LINE, C_LINE, AUTO_T
    }

    private Bitmap bitmap;
    private Matrix matrix = new Matrix();
    private float[] matrixValues = new float[9];

    private RectF tRoi = new RectF(100, 200, 250, 400);
    private RectF cRoi = new RectF(300, 200, 450, 400);
    private TSpotDetector.Mask tMask;
    private boolean autoTEnabled;
    private final Path tOutline = new Path();
    private final Path screenOutline = new Path();
    private final RectF outlineBounds = new RectF();
    private boolean multiTouch;
    private OnImageTapListener imageTapListener;

    private RoiMode currentMode = RoiMode.NONE;

    private Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Paint tRoiPaint = new Paint();
    private Paint cRoiPaint = new Paint();
    private Paint textPaint = new Paint();
    private Paint borderPaint = new Paint();

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    private float lastTouchX, lastTouchY;
    private boolean isDraggingRoi = false;
    private boolean isDraggingEdge = false;
    private int activeEdge = -1;
    private RectF activeRoi = null;
    private static final float EDGE_THRESHOLD = 30f;
    private static final float MIN_ROI_SIZE = 40f;

    private OnRoiChangedListener listener;

    public interface OnRoiChangedListener {
        void onRoiChanged(RoiMode mode, RectF roi);
    }

    public interface OnImageTapListener {
        void onImageTap(float x, float y);
    }

    public RoiSelectView(Context context) {
        super(context);
        init(context);
    }

    public RoiSelectView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public RoiSelectView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        tRoiPaint.setColor(ContextCompat.getColor(context, R.color.roi_t_line));
        tRoiPaint.setStyle(Paint.Style.STROKE);
        tRoiPaint.setStrokeWidth(3f);
        tRoiPaint.setAntiAlias(true);

        cRoiPaint.setColor(ContextCompat.getColor(context, R.color.roi_c_line));
        cRoiPaint.setStyle(Paint.Style.STROKE);
        cRoiPaint.setStrokeWidth(3f);

        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(36f);
        textPaint.setFakeBoldText(true);

        borderPaint.setColor(0x80FFFFFF);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1f);

        scaleDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());
    }

    public void setBitmap(Bitmap bmp) {
        this.bitmap = bmp;
        autoTEnabled = false;
        setTMask(null);
        if (bmp != null) {
            float scaleX = (float) getWidth() / bmp.getWidth();
            float scaleY = (float) getHeight() / bmp.getHeight();
            float scale = Math.min(scaleX, scaleY);
            matrix.setScale(scale, scale);
            float dx = (getWidth() - bmp.getWidth() * scale) / 2f;
            float dy = (getHeight() - bmp.getHeight() * scale) / 2f;
            matrix.postTranslate(dx, dy);

            float imgW = bmp.getWidth() * scale;
            float imgH = bmp.getHeight() * scale;
            tRoi.set(dx + imgW * 0.15f, dy + imgH * 0.25f, dx + imgW * 0.35f, dy + imgH * 0.75f);
            cRoi.set(dx + imgW * 0.55f, dy + imgH * 0.25f, dx + imgW * 0.75f, dy + imgH * 0.75f);
        }
        invalidate();
    }

    public Bitmap getBitmap() { return bitmap; }

    public void setCurrentMode(RoiMode mode) {
        this.currentMode = mode;
        if (mode == RoiMode.AUTO_T) autoTEnabled = true;
        if (mode == RoiMode.T_LINE) {
            autoTEnabled = false;
            setTMask(null);
        }
        invalidate();
    }

    public boolean isAutoTEnabled() {
        return autoTEnabled;
    }

    public boolean isPickingTSpot() {
        return currentMode == RoiMode.AUTO_T;
    }

    public TSpotDetector.Mask getTMask() {
        return tMask;
    }

    public void setTMask(TSpotDetector.Mask mask) {
        tMask = mask;
        tOutline.rewind();
        if (mask != null) {
            for (int y = 0; y < mask.height; y++) {
                for (int x = 0; x < mask.width; x++) {
                    if (!mask.contains(x, y)) continue;
                    int left = mask.left + x;
                    int top = mask.top + y;
                    if (!mask.contains(x, y - 1)) addOutlineEdge(left, top, left + 1, top);
                    if (!mask.contains(x + 1, y)) addOutlineEdge(left + 1, top, left + 1, top + 1);
                    if (!mask.contains(x, y + 1)) addOutlineEdge(left + 1, top + 1, left, top + 1);
                    if (!mask.contains(x - 1, y)) addOutlineEdge(left, top + 1, left, top);
                }
            }
        }
        invalidate();
    }

    private void addOutlineEdge(int x0, int y0, int x1, int y1) {
        tOutline.moveTo(x0, y0);
        tOutline.lineTo(x1, y1);
    }

    public void setOnImageTapListener(OnImageTapListener listener) {
        imageTapListener = listener;
    }

    public RectF getTRoi() { return new RectF(tRoi); }
    public RectF getCRoi() { return new RectF(cRoi); }

    public void setTRoi(RectF roi) { tRoi.set(roi); invalidate(); }
    public void setCRoi(RectF roi) { cRoi.set(roi); invalidate(); }

    public RectF getTRoiImageCoords() { return screenToImage(tRoi); }
    public RectF getCRoiImageCoords() { return screenToImage(cRoi); }

    public void setOnRoiChangedListener(OnRoiChangedListener l) { this.listener = l; }

    private RectF screenToImage(RectF screenRect) {
        if (bitmap == null) return new RectF(screenRect);
        Matrix inverse = new Matrix();
        matrix.invert(inverse);
        RectF imgRect = new RectF();
        inverse.mapRect(imgRect, screenRect);
        return imgRect;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF1A1A2E);

        if (bitmap != null) {
            canvas.drawBitmap(bitmap, matrix, bitmapPaint);
        }

        if (tMask != null) {
            tOutline.transform(matrix, screenOutline);
            canvas.drawPath(screenOutline, tRoiPaint);
            screenOutline.computeBounds(outlineBounds, true);
            canvas.drawText("T", outlineBounds.left, outlineBounds.top - 8, textPaint);
        } else if (!autoTEnabled) {
            drawRoi(canvas, tRoi, tRoiPaint, "T");
        }
        drawRoi(canvas, cRoi, cRoiPaint, "C");

        if (currentMode == RoiMode.T_LINE || currentMode == RoiMode.C_LINE) {
            Paint activePaint = currentMode == RoiMode.T_LINE ? tRoiPaint : cRoiPaint;
            RectF active = currentMode == RoiMode.T_LINE ? tRoi : cRoi;
            Paint fill = new Paint();
            fill.setColor(activePaint.getColor());
            fill.setAlpha(30);
            canvas.drawRect(active, fill);
        }
    }

    private void drawRoi(Canvas canvas, RectF roi, Paint paint, String label) {
        canvas.drawRect(roi, paint);
        canvas.drawText(label, roi.left + 8, roi.top - 8, textPaint);

        float handleSize = 12f;
        float[] corners = {roi.left, roi.top, roi.right, roi.top, roi.right, roi.bottom, roi.left, roi.bottom};
        for (int i = 0; i < corners.length; i += 2) {
            canvas.drawCircle(corners[i], corners[i + 1], handleSize, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (currentMode == RoiMode.AUTO_T) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) multiTouch = false;
            if (event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) multiTouch = true;
            scaleDetector.onTouchEvent(event);
            gestureDetector.onTouchEvent(event);
            return true;
        }
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = x;
                lastTouchY = y;
                activeRoi = null;
                activeEdge = -1;

                if (currentMode != RoiMode.NONE) {
                    RectF roi = currentMode == RoiMode.T_LINE ? tRoi : cRoi;
                    int edge = getEdge(roi, x, y);
                    if (edge >= 0) {
                        isDraggingEdge = true;
                        activeEdge = edge;
                        activeRoi = roi;
                    } else if (roi.contains(x, y)) {
                        isDraggingRoi = true;
                        activeRoi = roi;
                    }
                }
                break;

            case MotionEvent.ACTION_MOVE:
                float dx = x - lastTouchX;
                float dy = y - lastTouchY;
                lastTouchX = x;
                lastTouchY = y;

                if (isDraggingEdge && activeRoi != null) {
                    moveEdge(activeRoi, activeEdge, dx, dy);
                    invalidate();
                    if (listener != null) {
                        listener.onRoiChanged(currentMode, new RectF(activeRoi));
                    }
                } else if (isDraggingRoi && activeRoi != null) {
                    activeRoi.offset(dx, dy);
                    invalidate();
                    if (listener != null) {
                        listener.onRoiChanged(currentMode, new RectF(activeRoi));
                    }
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDraggingRoi = false;
                isDraggingEdge = false;
                activeRoi = null;
                activeEdge = -1;
                break;
        }

        return true;
    }

    private PointF imagePoint(float x, float y) {
        Matrix inverse = new Matrix();
        if (bitmap == null || !matrix.invert(inverse)) return null;
        float[] point = {x, y};
        inverse.mapPoints(point);
        return new PointF(point[0], point[1]);
    }

    private int getEdge(RectF roi, float x, float y) {
        boolean nearLeft = Math.abs(x - roi.left) < EDGE_THRESHOLD;
        boolean nearRight = Math.abs(x - roi.right) < EDGE_THRESHOLD;
        boolean nearTop = Math.abs(y - roi.top) < EDGE_THRESHOLD;
        boolean nearBottom = Math.abs(y - roi.bottom) < EDGE_THRESHOLD;

        if (nearLeft && nearTop) return 0;
        if (nearRight && nearTop) return 1;
        if (nearRight && nearBottom) return 2;
        if (nearLeft && nearBottom) return 3;
        if (nearLeft) return 4;
        if (nearRight) return 5;
        if (nearTop) return 6;
        if (nearBottom) return 7;
        return -1;
    }

    private void moveEdge(RectF roi, int edge, float dx, float dy) {
        switch (edge) {
            case 0:
                roi.left = Math.min(roi.left + dx, roi.right - MIN_ROI_SIZE);
                roi.top = Math.min(roi.top + dy, roi.bottom - MIN_ROI_SIZE);
                break;
            case 1:
                roi.right = Math.max(roi.right + dx, roi.left + MIN_ROI_SIZE);
                roi.top = Math.min(roi.top + dy, roi.bottom - MIN_ROI_SIZE);
                break;
            case 2:
                roi.right = Math.max(roi.right + dx, roi.left + MIN_ROI_SIZE);
                roi.bottom = Math.max(roi.bottom + dy, roi.top + MIN_ROI_SIZE);
                break;
            case 3:
                roi.left = Math.min(roi.left + dx, roi.right - MIN_ROI_SIZE);
                roi.bottom = Math.max(roi.bottom + dy, roi.top + MIN_ROI_SIZE);
                break;
            case 4:
                roi.left = Math.min(roi.left + dx, roi.right - MIN_ROI_SIZE);
                break;
            case 5:
                roi.right = Math.max(roi.right + dx, roi.left + MIN_ROI_SIZE);
                break;
            case 6:
                roi.top = Math.min(roi.top + dy, roi.bottom - MIN_ROI_SIZE);
                break;
            case 7:
                roi.bottom = Math.max(roi.bottom + dy, roi.top + MIN_ROI_SIZE);
                break;
        }
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            if (bitmap == null) return false;
            float scaleFactor = detector.getScaleFactor();
            float focusX = detector.getFocusX();
            float focusY = detector.getFocusY();
            matrix.postScale(scaleFactor, scaleFactor, focusX, focusY);
            if (currentMode == RoiMode.AUTO_T) {
                // Keep both selections over the same pixels while inspecting the contour.
                Matrix zoom = new Matrix();
                zoom.setScale(scaleFactor, scaleFactor, focusX, focusY);
                zoom.mapRect(tRoi);
                zoom.mapRect(cRoi);
            }
            invalidate();
            return true;
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onSingleTapUp(MotionEvent event) {
            if (currentMode != RoiMode.AUTO_T || multiTouch || imageTapListener == null) return false;
            PointF point = imagePoint(event.getX(), event.getY());
            if (point == null || point.x < 0 || point.y < 0
                    || point.x >= bitmap.getWidth() || point.y >= bitmap.getHeight()) return false;
            imageTapListener.onImageTap(point.x, point.y);
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
            boolean panAutoT = currentMode == RoiMode.AUTO_T && !multiTouch;
            if (panAutoT || (currentMode == RoiMode.NONE && !isDraggingRoi && !isDraggingEdge)) {
                matrix.postTranslate(-distanceX, -distanceY);
                tRoi.offset(-distanceX, -distanceY);
                cRoi.offset(-distanceX, -distanceY);
                invalidate();
            }
            return true;
        }
    }
}
