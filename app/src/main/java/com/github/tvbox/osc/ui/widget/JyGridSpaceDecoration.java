package com.github.tvbox.osc.ui.widget;

import android.graphics.Rect;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * 聚映：网格列间距 / 行间距（左右边缘用 RecyclerView 的 padding 控制）
 */
public class JyGridSpaceDecoration extends RecyclerView.ItemDecoration {

    private final int spanCount;
    private final int hSpace;
    private final int vSpace;

    public JyGridSpaceDecoration(int spanCount, int hSpacePx, int vSpacePx) {
        this.spanCount = spanCount;
        this.hSpace = hSpacePx;
        this.vSpace = vSpacePx;
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int position = parent.getChildAdapterPosition(view);
        if (position < 0) return;
        int column = position % spanCount;
        outRect.left = column * hSpace / spanCount;
        outRect.right = hSpace - (column + 1) * hSpace / spanCount;
        outRect.top = 0;
        outRect.bottom = vSpace;
    }
}
