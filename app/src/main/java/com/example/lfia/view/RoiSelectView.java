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
        NONE, T_LINE, C_LINE, AUTO_T, AUTO_C
    }

    public enum Region { T, C }

    private static final class AutoOutline {
        boolean enabled;
        TSpotDetector.Mask mask;
        final Path path = new Path();
    }

    private Bitmap bitmap;
    private Matrix matrix = new Matrix();
    private float[] matrixValues = new float[9];

    // Keep the manual circle in image coordinates, like the automatic outline.
    private final RectF tCircle = new RectF();
    private final RectF screenCircle = new RectF();
    private final PointF circleDragOffset = new PointF();
    private boolean movingCircle;
    private boolean resizingCircle;
    private float circleHandleRadius;
    private RectF cRoi = new RectF(300, 200, 450, 400);
    private final AutoOutline autoT = new AutoOutline();
    private final AutoOutline autoC = new AutoOutline();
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
        circleHandleRadius = 10f * getResources().getDisplayMetrics().density;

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
        clearAutoOutline(Region.T);
        clearAutoOutline(Region.C);
        tCircle.setEmpty();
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
            float radius = Math.min(bmp.getWidth() * 0.10f, bmp.getHeight() * 0.25f);
            setCircle(bmp.getWidth() * 0.25f, bmp.getHeight() * 0.5f, radius);
            cRoi.set(dx + imgW * 0.55f, dy + imgH * 0.25f, dx + imgW * 0.75f, dy + imgH * 0.75f);
        }
        invalidate();
    }

    public Bitmap getBitmap() { return bitmap; }

    public void setCurrentMode(RoiMode mode) {
        this.currentMode = mode;
        Region automaticRegion = getAutomaticRegion();
        if (automaticRegion != null) autoOutline(automaticRegion).enabled = true;
        if (mode == RoiMode.T_LINE) clearAutoOutline(Region.T);
        if (mode == RoiMode.C_LINE) clearAutoOutline(Region.C);
        invalidate();
    }

    public Region getAutomaticRegion() {
        if (currentMode == RoiMode.AUTO_T) return Region.T;
        if (currentMode == RoiMode.AUTO_C) return Region.C;
        return null;
    }

    private AutoOutline autoOutline(Region region) {
        return region == Region.T ? autoT : autoC;
    }

    private void clearAutoOutline(Region region) {
        autoOutline(region).enabled = false;
        setAutoMask(region, null);
    }

    public boolean isAutoEnabled(Region region) {
        return autoOutline(region).enabled;
    }

    public TSpotDetector.Mask getAutoMask(Region region) {
        return autoOutline(region).mask;
    }

    public void setAutoMask(Region region, TSpotDetector.Mask mask) {
        AutoOutline outline = autoOutline(region);
        outline.mask = mask;
        Path path = outline.path;
        path.rewind();
        if (mask != null) {
            for (int y = 0; y < mask.height; y++) {
                for (int x = 0; x < mask.width; x++) {
                    if (!mask.contains(x, y)) continue;
                    int left = mask.left + x;
                    int top = mask.top + y;
                    if (!mask.contains(x, y - 1)) addOutlineEdge(path, left, top, left + 1, top);
                    if (!mask.contains(x + 1, y)) addOutlineEdge(path, left + 1, top, left + 1, top + 1);
                    if (!mask.contains(x, y + 1)) addOutlineEdge(path, left + 1, top + 1, left, top + 1);
                    if (!mask.contains(x - 1, y)) addOutlineEdge(path, left, top + 1, left, top);
                }
            }
        }
        invalidate();
    }

    private void addOutlineEdge(Path path, int x0, int y0, int x1, int y1) {
        path.moveTo(x0, y0);
        path.lineTo(x1, y1);
    }

    public void setOnImageTapListener(OnImageTapListener listener) {
        imageTapListener = listener;
    }

    public RectF getCRoi() { return new RectF(cRoi); }

    public void setCRoi(RectF roi) { cRoi.set(roi); invalidate(); }

    public RectF getTCircleImageCoords() { return new RectF(tCircle); }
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

        if (autoT.enabled) {
            drawAutoOutline(canvas, autoT, tRoiPaint, "T");
        } else if (!tCircle.isEmpty()) {
            drawTCircle(canvas);
        }
        if (autoC.enabled) {
            drawAutoOutline(canvas, autoC, cRoiPaint, "C");
        } else {
            drawRoi(canvas, cRoi, cRoiPaint, "C");
        }

        if (currentMode == RoiMode.C_LINE) {
            Paint fill = new Paint();
            fill.setColor(cRoiPaint.getColor());
            fill.setAlpha(30);
            canvas.drawRect(cRoi, fill);
        }
    }

    private void drawAutoOutline(Canvas canvas, AutoOutline outline, Paint paint, String label) {
        if (outline.mask == null) return;
        outline.path.transform(matrix, screenOutline);
        canvas.drawPath(screenOutline, paint);
        screenOutline.computeBounds(outlineBounds, true);
        canvas.drawText(label, outlineBounds.left, outlineBounds.top - 8, textPaint);
    }

    private void drawTCircle(Canvas canvas) {
        matrix.mapRect(screenCircle, tCircle);
        float radius = screenCircle.width() / 2f;
        float centerY = screenCircle.centerY();
        canvas.drawCircle(screenCircle.centerX(), centerY, radius, tRoiPaint);
        canvas.drawText("T", screenCircle.left, screenCircle.top - 8, textPaint);
        if (currentMode == RoiMode.T_LINE) {
            canvas.drawCircle(screenCircle.right, centerY,
                    Math.min(circleHandleRadius, radius / 2f), tRoiPaint);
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
        if (getAutomaticRegion() != null) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) multiTouch = false;
            if (event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) multiTouch = true;
            scaleDetector.onTouchEvent(event);
            gestureDetector.onTouchEvent(event);
            return true;
        }
        if (currentMode == RoiMode.T_LINE) return handleTCircleTouch(event);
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

                if (currentMode == RoiMode.C_LINE) {
                    int edge = getEdge(cRoi, x, y);
                    if (edge >= 0) {
                        isDraggingEdge = true;
                        activeEdge = edge;
                        activeRoi = cRoi;
                    } else if (cRoi.contains(x, y)) {
                        isDraggingRoi = true;
                        activeRoi = cRoi;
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

    private boolean handleTCircleTouch(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            movingCircle = false;
            resizingCircle = false;
            PointF point = imagePoint(event.getX(), event.getY());
            if (point == null || tCircle.isEmpty()) return true;
            matrix.mapRect(screenCircle, tCircle);
            float radius = screenCircle.width() / 2f;
            resizingCircle = Math.hypot(event.getX() - screenCircle.right,
                    event.getY() - screenCircle.centerY()) <= Math.min(1.5f * circleHandleRadius, 0.65f * radius);
            movingCircle = !resizingCircle && Math.hypot(event.getX() - screenCircle.centerX(),
                    event.getY() - screenCircle.centerY()) <= radius;
            circleDragOffset.set((resizingCircle ? tCircle.right : tCircle.centerX()) - point.x,
                    tCircle.centerY() - point.y);
        } else if (action == MotionEvent.ACTION_POINTER_DOWN
                || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            movingCircle = false;
            resizingCircle = false;
        } else if (action == MotionEvent.ACTION_MOVE && (movingCircle || resizingCircle)) {
            PointF point = imagePoint(event.getX(), event.getY());
            if (point != null) updateTCircle(point);
        }
        return true;
    }

    private void updateTCircle(PointF point) {
        float x = tCircle.centerX();
        float y = tCircle.centerY();
        float radius = tCircle.width() / 2f;
        if (resizingCircle) {
            float maxRadius = Math.min(Math.min(x, bitmap.getWidth() - x),
                    Math.min(y, bitmap.getHeight() - y));
            radius = Math.min(maxRadius, Math.max(1f, point.x + circleDragOffset.x - x));
        } else {
            x = Math.max(radius, Math.min(point.x + circleDragOffset.x, bitmap.getWidth() - radius));
            y = Math.max(radius, Math.min(point.y + circleDragOffset.y, bitmap.getHeight() - radius));
        }
        setCircle(x, y, radius);
        invalidate();
        if (listener != null) listener.onRoiChanged(RoiMode.T_LINE, getTCircleImageCoords());
    }

    private void setCircle(float x, float y, float radius) {
        tCircle.set(x - radius, y - radius, x + radius, y + radius);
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
            if (getAutomaticRegion() != null || currentMode == RoiMode.T_LINE) {
                // Keep the C reference over the same pixels while zooming in either T mode.
                Matrix zoom = new Matrix();
                zoom.setScale(scaleFactor, scaleFactor, focusX, focusY);
                zoom.mapRect(cRoi);
            }
            invalidate();
            return true;
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onSingleTapUp(MotionEvent event) {
            if (getAutomaticRegion() == null || multiTouch || imageTapListener == null) return false;
            PointF point = imagePoint(event.getX(), event.getY());
            if (point == null || point.x < 0 || point.y < 0
                    || point.x >= bitmap.getWidth() || point.y >= bitmap.getHeight()) return false;
            imageTapListener.onImageTap(point.x, point.y);
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
            boolean panAutomatic = getAutomaticRegion() != null && !multiTouch;
            if (panAutomatic || (currentMode == RoiMode.NONE && !isDraggingRoi && !isDraggingEdge)) {
                matrix.postTranslate(-distanceX, -distanceY);
                cRoi.offset(-distanceX, -distanceY);
                invalidate();
            }
            return true;
        }
    }
}
