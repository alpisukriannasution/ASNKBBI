package com.asnproject.asnkbbi.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;
import android.widget.ListView;

import com.asnproject.asnkbbi.R;
import com.asnproject.asnkbbi.data.Word;

/**
 * Menganimasikan tinggi entri yang dibuka atau ditutup. Tinggi daftar ikut digerakkan agar kartu
 * di belakangnya melebar bersamaan, tidak melompat.
 */
final class RowExpander {
    private final ListView mList;
    private final WordAdapter mAdapter;
    private ValueAnimator mAnimator;
    private ViewTreeObserver.OnPreDrawListener mPending;

    RowExpander(ListView list, WordAdapter adapter) {
        mList = list;
        mAdapter = adapter;
    }

    void toggle(final Word word, final int position, View row) {
        final int startRow = row.getHeight();
        final int startList = mList.getHeight();
        final int firstPosition = mList.getFirstVisiblePosition();
        final int firstTop = mList.getChildAt(0).getTop();
        cancel();

        word.toggleExpanded();
        mAdapter.notifyDataSetChanged();

        // Tunggu tata letak akhir, lalu mulai dari ukuran semula sebelum sempat digambar.
        mPending = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                removePending();
                View target = mList.getChildAt(position - mList.getFirstVisiblePosition());
                if (target == null || target.getHeight() == startRow) return true;
                animate(word, startRow, target.getHeight(), startList, mList.getHeight());
                mList.setSelectionFromTop(firstPosition, firstTop - mList.getPaddingTop());
                return false;
            }
        };
        mList.getViewTreeObserver().addOnPreDrawListener(mPending);
    }

    private void animate(final Word word, final int startRow, final int endRow,
                         final int startList, final int endList) {
        apply(word, startRow, startRow, endRow, startList, endList);
        mAnimator = ValueAnimator.ofInt(startRow, endRow);
        mAnimator.setDuration(mList.getResources().getInteger(R.integer.asn_motion_expand));
        mAnimator.setInterpolator(new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        mAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                apply(word, (int) animation.getAnimatedValue(),
                        startRow, endRow, startList, endList);
            }
        });
        mAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mAnimator = null;
                mAdapter.setRowHeight(null, -1, mList);
                setListHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        mAnimator.start();
    }

    private void apply(Word word, int rowHeight, int startRow, int endRow,
                       int startList, int endList) {
        mAdapter.setRowHeight(word, rowHeight, mList);
        setListHeight(endRow > startRow
                ? Math.min(endList, startList + rowHeight - startRow)
                : Math.min(startList, endList + rowHeight - endRow));
    }

    private void setListHeight(int height) {
        ViewGroup.LayoutParams params = mList.getLayoutParams();
        if (params.height == height) return;
        params.height = height;
        mList.setLayoutParams(params);
    }

    private void removePending() {
        if (mPending == null) return;
        mList.getViewTreeObserver().removeOnPreDrawListener(mPending);
        mPending = null;
    }

    /** Menghentikan animasi dan mengembalikan ukuran normal. */
    void cancel() {
        removePending();
        if (mAnimator != null) mAnimator.cancel();
    }
}
