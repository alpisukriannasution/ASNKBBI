package com.asnproject.asnkbbi.util;

import android.graphics.Paint;
import android.text.Spanned;
import android.text.style.LineHeightSpan;

final class SectionSpacingSpan implements LineHeightSpan {
    private final int mTop;
    private final int mBottom;

    SectionSpacingSpan(int topPx, int bottomPx) {
        mTop = topPx;
        mBottom = bottomPx;
    }

    @Override
    public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int v,
                             Paint.FontMetricsInt fm) {
        Spanned sp = (Spanned) text;
        if (start == sp.getSpanStart(this)) {
            fm.ascent -= mTop;
            fm.top -= mTop;
        }
        if (end >= sp.getSpanEnd(this)) {
            fm.descent += mBottom;
            fm.bottom += mBottom;
        }
    }
}
