package com.asnproject.asnkbbi.util;

import android.content.Context;
import android.graphics.Typeface;

import androidx.core.content.res.ResourcesCompat;

import com.asnproject.asnkbbi.R;

public final class Fonts {
    private static Typeface sRegular;
    private static Typeface sSemiBold;

    private Fonts() {}

    public static Typeface regular(Context c) {
        if (sRegular == null) sRegular = load(c, R.font.poppins_regular);
        return sRegular;
    }

    public static Typeface semibold(Context c) {
        if (sSemiBold == null) sSemiBold = load(c, R.font.poppins_semibold);
        return sSemiBold;
    }

    private static Typeface load(Context c, int id) {
        Typeface t = ResourcesCompat.getFont(c.getApplicationContext(), id);
        return t != null ? t : Typeface.DEFAULT;
    }
}
