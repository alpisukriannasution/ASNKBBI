package com.asnproject.asnkbbi.util;

import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;

public final class CustomTypefaceSpan extends MetricAffectingSpan {
    private static final float ITALIC_SKEW = -0.2f;

    private final Typeface mTypeface;
    private final boolean mItalic;
    private final boolean mResetLetterSpacing;

    private CustomTypefaceSpan(Typeface typeface, boolean italic, boolean resetLetterSpacing) {
        mTypeface = typeface;
        mItalic = italic;
        mResetLetterSpacing = resetLetterSpacing;
    }

    public static CustomTypefaceSpan of(Typeface typeface) {
        return new CustomTypefaceSpan(typeface, false, false);
    }

    public static CustomTypefaceSpan italic(Typeface typeface) {
        return new CustomTypefaceSpan(typeface, true, false);
    }

    /**
     * Gaya teks sub-section-heading ("Definisi", "Contoh", "Turunan", dst.): huruf normal
     * dengan weight semibold, tanpa pengaturan jarak antarkarakter (letter spacing = 0) agar
     * tidak terlihat meregang dan jelas berbeda dari teks definisi.
     */
    public static CustomTypefaceSpan heading(Typeface semiboldTypeface) {
        return new CustomTypefaceSpan(semiboldTypeface, false, true);
    }

    @Override
    public void updateDrawState(TextPaint paint) {
        apply(paint);
    }

    @Override
    public void updateMeasureState(TextPaint paint) {
        apply(paint);
    }

    private void apply(TextPaint paint) {
        paint.setTypeface(mTypeface);
        paint.setFakeBoldText(false);
        if (mItalic) paint.setTextSkewX(ITALIC_SKEW);
        if (mResetLetterSpacing) paint.setLetterSpacing(0f);
    }
}
