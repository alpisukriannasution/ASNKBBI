package com.asnproject.asnkbbi.util;

import android.content.Context;
import android.graphics.Typeface;

import androidx.core.content.res.ResourcesCompat;

import com.asnproject.asnkbbi.R;

public final class Fonts {
    private static Typeface sRegular;
    private static Typeface sBold;

    private Fonts() {}

    public static Typeface regular(Context c) {
        if (sRegular == null) sRegular = load(c, R.font.manrope_regular);
        return sRegular;
    }

    public static Typeface bold(Context c) {
        if (sBold == null) sBold = load(c, R.font.manrope_bold);
        return sBold;
    }

    private static Typeface load(Context c, int id) {
        Typeface t = ResourcesCompat.getFont(c.getApplicationContext(), id);
        return t != null ? t : Typeface.DEFAULT;
    }
}
