package com.github.tvbox.osc.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 聚映 0.1.79：横屏第二行的弹幕开关图标。
 * 方框里一个「弹」字，右下角一个小开关；开=橙色滑块在右，关=整体降透明度。
 */
public class JyDanmuSwitchView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private boolean on = true;

    public JyDanmuSwitchView(Context context) {
        this(context, null);
    }

    public JyDanmuSwitchView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean value) {
        if (on == value) return;
        on = value;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = (int) (26 * density);
        int w = resolveSize(size, widthMeasureSpec);
        int h = resolveSize(size, heightMeasureSpec);
        size = Math.min(w, h);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float s = Math.min(getWidth(), getHeight());
        float alpha = on ? 1f : 0.55f;

        // 方框 + 「弹」
        float frame = s * 0.74f;
        float stroke = 1.2f * density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha((int) (255 * alpha));
        RectF rect = new RectF(stroke / 2f + 1f, stroke / 2f + 1f, frame, frame);
        canvas.drawRoundRect(rect, 2.8f * density, 2.8f * density, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha((int) (255 * alpha));
        paint.setTextSize(s * 0.38f);
        paint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = paint.getFontMetrics();
        float cx = (stroke / 2f + 1f + frame) / 2f;
        float cy = (stroke / 2f + 1f + frame) / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText("弹", cx, cy, paint);

        // 右下角小开关
        float trackW = s * 0.46f;
        float trackH = s * 0.26f;
        float right = s;
        float bottom = s;
        RectF track = new RectF(right - trackW, bottom - trackH, right, bottom);
        paint.setColor(on ? 0xFFFF5A2C : 0x66FFFFFF);
        paint.setAlpha(on ? 255 : (int) (255 * alpha));
        canvas.drawRoundRect(track, trackH / 2f, trackH / 2f, paint);

        float knob = trackH / 2f - 1.0f * density;
        float knobX = on ? track.right - trackH / 2f : track.left + trackH / 2f;
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha((int) (255 * alpha));
        canvas.drawCircle(knobX, track.centerY(), knob, paint);
    }
}
