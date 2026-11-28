package com.github.tvbox.osc.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 聚映 0.1.79l：二级浮层里用的小开关（跳片「自动跳过片头片尾」等）。
 *
 * 只做视觉，点击由外部 setOnClickListener 处理；宽 26dp、高 14dp，开=品牌橙、关=55% 白。
 */
public class JyMiniSwitch extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private boolean on;

    public JyMiniSwitch(Context context) {
        this(context, null);
    }

    public JyMiniSwitch(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClickable(true);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean on) {
        if (this.on == on) {
            invalidate();
            return;
        }
        this.on = on;
        invalidate();
    }

    public void toggle() {
        setOn(!on);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        setMeasuredDimension(dp(26), dp(14));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float r = h / 2f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? 0xFFFF5A2C : 0x33FFFFFF);
        track.set(0, 0, w, h);
        canvas.drawRoundRect(track, r, r, paint);

        float knobR = r - dp(1.6f);
        float cx = on ? w - r : r;
        paint.setColor(on ? 0xFFFFFFFF : 0xD9FFFFFF);
        canvas.drawCircle(cx, h / 2f, knobR, paint);
    }
}
