package com.github.tvbox.osc.ui.widget;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.github.tvbox.osc.R;

import java.util.ArrayList;
import java.util.List;

/**
 * 聚映：搜索历史标签容器（B 站式小标签，自动换行）。
 * 原生 FlowLayout 的标签尺寸由内部字段猜算，实测会撑到几十 dp 宽；这里改成自己量自己布，
 * 高度固定 30dp、圆角 6dp、内边距 13dp/6dp、字号 13sp，全部按 dp 精确控制。
 */
public class JyTagFlowLayout extends ViewGroup {

    public interface OnTagClickListener {
        void onTagClick(String tag);
    }

    private final List<String> tags = new ArrayList<>();
    private OnTagClickListener listener;

    private final int hSpacing;
    private final int vSpacing;

    public JyTagFlowLayout(Context context) {
        this(context, null);
    }

    public JyTagFlowLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public JyTagFlowLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float d = getResources().getDisplayMetrics().density;
        hSpacing = (int) (9 * d);
        vSpacing = (int) (9 * d);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    public void setTags(List<String> list, OnTagClickListener l) {
        this.listener = l;
        this.tags.clear();
        if (list != null) {
            for (String s : list) {
                if (!TextUtils.isEmpty(s)) tags.add(s);
            }
        }
        rebuild();
    }

    private void rebuild() {
        removeAllViews();
        int maxW = dp(230);
        for (final String tag : tags) {
            TextView tv = new TextView(getContext());
            tv.setText(tag);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setTextColor(ContextCompat.getColor(getContext(), R.color.jy_chip_text));
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setMaxWidth(maxW);
            tv.setIncludeFontPadding(false);
            tv.setPadding(dp(13), 0, dp(13), 0);
            Drawable bg = ContextCompat.getDrawable(getContext(), R.drawable.jy_chip_history);
            if (bg != null) {
                tv.setBackground(bg.mutate());
            }
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (listener != null) listener.onTagClick(tag);
                }
            });
            LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(30));
            addView(tv, lp);
        }
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int available = widthSize - getPaddingLeft() - getPaddingRight();
        if (available <= 0) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int lineWidth = 0;
        int lineHeight = 0;
        int totalHeight = getPaddingTop() + getPaddingBottom();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            measureChild(child, MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST), heightMeasureSpec);
            int w = child.getMeasuredWidth();
            int h = child.getMeasuredHeight();
            if (lineWidth > 0 && lineWidth + hSpacing + w > available) {
                totalHeight += lineHeight + vSpacing;
                lineWidth = 0;
                lineHeight = 0;
            }
            lineWidth += (lineWidth > 0 ? hSpacing : 0) + w;
            lineHeight = Math.max(lineHeight, h);
        }
        totalHeight += lineHeight;
        setMeasuredDimension(widthSize, resolveSize(totalHeight, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int available = getWidth() - getPaddingLeft() - getPaddingRight();
        int x = getPaddingLeft();
        int y = getPaddingTop();
        int lineHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int w = child.getMeasuredWidth();
            int h = child.getMeasuredHeight();
            if (x - getPaddingLeft() > 0 && x - getPaddingLeft() + w > available) {
                x = getPaddingLeft();
                y += lineHeight + vSpacing;
                lineHeight = 0;
            }
            child.layout(x, y, x + w, y + h);
            x += w + hSpacing;
            lineHeight = Math.max(lineHeight, h);
        }
    }
}
