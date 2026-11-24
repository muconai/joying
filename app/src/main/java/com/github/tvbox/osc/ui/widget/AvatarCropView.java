package com.github.tvbox.osc.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * 聚映：圆形头像取景视图
 * 支持单指拖动、双指缩放、外部滑杆缩放；圆内区域为最终头像。
 */
public class AvatarCropView extends View {

    private Bitmap bitmap;
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float cx, cy, radius;
    private float scale = 1f;      // 当前缩放
    private float minScale = 1f;   // 覆盖圆所需的最小缩放
    private float maxScale = 3f;
    private float tx, ty;          // 平移

    private float lastX, lastY;
    private boolean dragging = false;
    private ScaleGestureDetector scaleDetector;

    public AvatarCropView(Context context) {
        this(context, null);
    }

    public AvatarCropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        maskPaint.setColor(0xCC000000);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dp(2));
        ringPaint.setColor(0xF2FFFFFF);
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                applyScale(scale * detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());
                return true;
            }
        });
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    public void setBitmap(Bitmap bm) {
        this.bitmap = bm;
        requestLayout();
        post(new Runnable() {
            @Override
            public void run() {
                resetTransform();
            }
        });
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w / 2f;
        cy = h / 2f;
        radius = Math.min(w, h) / 2f - dp(18);
        resetTransform();
    }

    private void resetTransform() {
        if (bitmap == null || radius <= 0) return;
        float bw = bitmap.getWidth(), bh = bitmap.getHeight();
        minScale = (radius * 2f) / Math.min(bw, bh);
        scale = minScale;
        tx = cx - bw * scale / 2f;
        ty = cy - bh * scale / 2f;
        clamp();
        invalidate();
        if (onZoomListener != null) onZoomListener.onZoomChanged(zoomProgress());
    }

    private void clamp() {
        if (bitmap == null) return;
        float bw = bitmap.getWidth() * scale;
        float bh = bitmap.getHeight() * scale;
        // 图片必须覆盖圆
        if (tx > cx - radius) tx = cx - radius;
        if (tx + bw < cx + radius) tx = cx + radius - bw;
        if (ty > cy - radius) ty = cy - radius;
        if (ty + bh < cy + radius) ty = cy + radius - bh;
    }

    private void applyScale(float target, float fx, float fy) {
        if (bitmap == null) return;
        float ns = Math.max(minScale, Math.min(maxScale * minScale, target));
        float ratio = ns / scale;
        tx = fx - (fx - tx) * ratio;
        ty = fy - (fy - ty) * ratio;
        scale = ns;
        clamp();
        invalidate();
        if (onZoomListener != null) onZoomListener.onZoomChanged(zoomProgress());
    }

    public float zoomProgress() {
        if (minScale <= 0) return 0f;
        return (scale / minScale - 1f) / 2f;
    }

    public void setZoomProgress(float p) {
        if (bitmap == null) return;
        p = Math.max(0f, Math.min(1f, p));
        applyScale(minScale * (1f + 2f * p), cx, cy);
    }

    public interface OnZoomListener {
        void onZoomChanged(float progress);
    }

    private OnZoomListener onZoomListener;

    public void setOnZoomListener(OnZoomListener l) {
        this.onZoomListener = l;
    }

    private Matrix drawMatrix() {
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postTranslate(tx, ty);
        return m;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) return;
        canvas.drawBitmap(bitmap, drawMatrix(), bmpPaint);
        Path outer = new Path();
        outer.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        Path circle = new Path();
        circle.addCircle(cx, cy, radius, Path.Direction.CW);
        outer.op(circle, Path.Op.DIFFERENCE);
        canvas.drawPath(outer, maskPaint);
        canvas.drawCircle(cx, cy, radius, ringPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (bitmap == null) return false;
        scaleDetector.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                lastY = event.getY();
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && event.getPointerCount() == 1) {
                    float x = event.getX(), y = event.getY();
                    tx += x - lastX;
                    ty += y - lastY;
                    lastX = x;
                    lastY = y;
                    clamp();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
        }
        return true;
    }

    /** 输出指定尺寸的方形头像（圆内内容） */
    public Bitmap crop(int size) {
        if (bitmap == null || radius <= 0) return null;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Matrix m = drawMatrix();
        Matrix outM = new Matrix();
        outM.postConcat(m);
        outM.postTranslate(-(cx - radius), -(cy - radius));
        float k = size / (radius * 2f);
        outM.postScale(k, k);
        c.drawBitmap(bitmap, outM, bmpPaint);
        return out;
    }

    public RectF circleRect() {
        return new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
    }
}
