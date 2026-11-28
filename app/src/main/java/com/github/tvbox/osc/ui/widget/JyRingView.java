package com.github.tvbox.osc.ui.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * 聚映 0.1.79：自绘加载环。
 * 原版用 ProgressBar + animated-rotate 包一张 190×190 的 PNG(icon_loading.png)，
 * 无论如何改 layout 宽高都只画出一小截弧，实测 40dp 的位置只有约 6dp 的弧。
 * 这里直接按 view 尺寸画，直径＝view 宽高，尺寸绝对可靠。
 */
public class JyRingView extends View {

    private static final int COLOR_ARC = 0xFFFF5A2C;   // 主题橙红
    private static final int COLOR_TRACK = 0x33FF5A2C; // 20% 轨道

    private final Paint mArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mOval = new RectF();
    private ValueAnimator mAnimator;
    private float mSweepStart = 0f;

    public JyRingView(Context context) {
        this(context, null);
    }

    public JyRingView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public JyRingView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mArcPaint.setStyle(Paint.Style.STROKE);
        mTrackPaint.setStyle(Paint.Style.STROKE);
        mArcPaint.setColor(COLOR_ARC);
        mTrackPaint.setColor(COLOR_TRACK);
        mArcPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    private float strokeDp() {
        float w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().density * 48;
        float dp = getResources().getDisplayMetrics().density;
        // 直径 ≥ 48dp 用 5dp 描边，更小用 4dp
        return (w / dp >= 48f ? 5f : 4f) * dp;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float stroke = strokeDp();
        mArcPaint.setStrokeWidth(stroke);
        mTrackPaint.setStrokeWidth(stroke * 0.55f);
        float half = stroke / 2f + stroke * 0.3f;
        mOval.set(half, half, getWidth() - half, getHeight() - half);
        // 底轨：整圈淡橙
        canvas.drawArc(mOval, 0f, 360f, false, mTrackPaint);
        // 旋转弧：300° 主体，跟着动画转
        canvas.drawArc(mOval, mSweepStart, 300f, false, mArcPaint);
    }

    private void ensureAnimator() {
        if (mAnimator != null) return;
        mAnimator = ValueAnimator.ofFloat(0f, 360f);
        mAnimator.setDuration(1000);
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                mSweepStart = (float) animation.getAnimatedValue();
                invalidate();
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ensureAnimator();
        if (getVisibility() == VISIBLE && !mAnimator.isStarted()) mAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mAnimator != null) mAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (mAnimator == null) ensureAnimator();
        if (visibility == VISIBLE) {
            if (!mAnimator.isStarted()) mAnimator.start();
        } else {
            if (mAnimator.isStarted()) mAnimator.cancel();
            mSweepStart = 0f;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        invalidate();
    }
}
