package com.asnproject.asnkbbi.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableContainer;
import android.provider.Settings;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.animation.DecelerateInterpolator;

import androidx.core.view.OneShotPreDrawListener;

import com.asnproject.asnkbbi.R;

/**
 * Gerak bersama: reveal bermasker saat aplikasi dibuka dan pemudaran lembut. Bila pengguna
 * menonaktifkan animasi di sistem (skala durasi animator = 0), keadaan akhir langsung dipakai.
 */
public final class Motion {
    private Motion() {}

    private static boolean enabled(Context c) {
        return Settings.Global.getFloat(c.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
    }

    /** Membuka {@code v} lewat masker lingkaran dari tengah, lalu menjalankan {@code onEnd}. */
    public static void reveal(final View v, final Runnable onEnd) {
        if (!enabled(v.getContext())) {
            onEnd.run();
            return;
        }
        v.setVisibility(View.INVISIBLE);
        OneShotPreDrawListener.add(v, new Runnable() {
            @Override
            public void run() {
                v.setVisibility(View.VISIBLE);
                if (!v.isAttachedToWindow() || v.getWidth() == 0) {
                    onEnd.run();
                    return;
                }
                int x = v.getWidth() / 2;
                int y = v.getHeight() / 2;
                Animator a = ViewAnimationUtils.createCircularReveal(
                        v, x, y, 0f, (float) Math.hypot(x, y));
                a.setDuration(v.getResources().getInteger(R.integer.asn_motion_reveal));
                a.setInterpolator(new DecelerateInterpolator());
                a.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        onEnd.run();
                    }
                });
                a.start();
            }
        });
    }

    /** Memudar dari {@code fromAlpha} ke penuh. */
    public static void fadeIn(View v, float fromAlpha) {
        v.animate().cancel();
        v.setAlpha(fromAlpha);
        v.animate()
                .alpha(1f)
                .setDuration(v.getResources().getInteger(R.integer.asn_motion_fade))
                .start();
    }

    /** Menampilkan view dengan pemudaran; tidak berkedip bila sudah tampil. */
    public static void show(View v) {
        if (v.getVisibility() == View.VISIBLE) return;
        v.setVisibility(View.VISIBLE);
        fadeIn(v, 0f);
    }

    /** Menghapus jeda pemudaran latar sentuh bila animasi dimatikan. */
    public static void snapSelector(Context c, Drawable selector) {
        if (!enabled(c) && selector instanceof DrawableContainer) {
            ((DrawableContainer) selector).setExitFadeDuration(0);
        }
    }
}
