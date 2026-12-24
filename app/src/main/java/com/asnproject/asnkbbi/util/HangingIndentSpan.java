package com.asnproject.asnkbbi.util;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.style.LeadingMarginSpan;

final class HangingIndentSpan implements LeadingMarginSpan {
    private final String mLabel;
    private final int mMargin;

    HangingIndentSpan(String label, int marginPx) {
        mLabel = label;
        mMargin = marginPx;
    }

    @Override
    public int getLeadingMargin(boolean first) {
        return mMargin;
    }

    @Override
    public void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline,
                                  int bottom, CharSequence text, int start, int end,
                                  boolean first, Layout layout) {
        if (!first) return;
        float left = dir > 0 ? x : x - p.measureText(mLabel);
        c.drawText(mLabel, left, baseline, p);
    }
}
