package com.github.tvbox.osc.ui.widget;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * 聚映 0.1.78j：固定 3:4 海报框。
 *
 * 之前是在 adapter 的 convert 里 post 一个 Runnable 去读 getWidth() 再写死高度，
 * 一旦 post 执行时拿到的是"上一次布局的旧宽度"（复用 / 首帧未测量完成），
 * 高度就会被算成 3 倍宽这种离谱值，卡片被拉成细长条；外层 Height 变化后
 * Glide 已经按旧尺寸裁好的位图又被 FIT_XY 铺满，看着就是"人脸被拉长"。
 *
 * 这里改成在 onMeasure 里按宽度约束算高度，每次测量都自洽，不依赖任何异步回调。
 */
public class JyRatioImageView extends AppCompatImageView {

    private static final float RATIO_H_OVER_W = 4f / 3f;

    public JyRatioImageView(Context context) {
        super(context);
    }

    public JyRatioImageView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public JyRatioImageView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wMode = MeasureSpec.getMode(widthMeasureSpec);
        int wSize = MeasureSpec.getSize(widthMeasureSpec);
        if (wMode != MeasureSpec.UNSPECIFIED && wSize > 0) {
            int h = Math.round(wSize * RATIO_H_OVER_W);
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }
}
