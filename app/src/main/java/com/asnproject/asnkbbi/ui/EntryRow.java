package com.asnproject.asnkbbi.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

import com.asnproject.asnkbbi.R;

/**
 * Baris entri: latar sentuh yang berubah warna secara lembut di belakang teks, dan tinggi yang
 * dapat ditentukan sementara selama animasi melebar atau menyempit.
 */
public class EntryRow extends LinearLayout {
    private final ColorDrawable mHighlight;
    private final int mColor;
    private float mLevel = 0f;
    private ValueAnimator mAnimator;
    private int mHeightOverride = -1;

    public EntryRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        mColor = ContextCompat.getColor(context, R.color.asn_chip);
        mHighlight = new ColorDrawable(Color.TRANSPARENT);
        setBackground(mHighlight);
    }

    /** Tinggi paksa dalam piksel; -1 berarti mengikuti isi. */
    void setHeightOverride(int height) {
        if (mHeightOverride == height) return;
        mHeightOverride = height;
        requestLayout();
    }

    /** Menghapus warna sentuh seketika, dipakai saat baris dipakai ulang untuk entri lain. */
    void clearHighlight() {
        if (mAnimator != null) {
            mAnimator.removeAllListeners();
            mAnimator.cancel();
            mAnimator = null;
        }
        setLevel(0f);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (mHeightOverride >= 0) setMeasuredDimension(getMeasuredWidth(), mHeightOverride);
    }

    @Override
    public void setPressed(boolean pressed) {
        boolean changed = pressed != isPressed();
        super.setPressed(pressed);
        if (!changed) return;
        if (pressed) {
            fadeTo(1f, R.integer.asn_motion_press_in);
        } else if (mAnimator == null || !mAnimator.isRunning()) {
            fadeTo(0f, R.integer.asn_motion_press_out);
        }
        // Ketukan singkat: warna dibiarkan selesai muncul dulu, lalu memudar (lihat fadeTo).
    }

    private void fadeTo(final float target, int durationRes) {
        if (mAnimator != null) {
            mAnimator.removeAllListeners();
            mAnimator.cancel();
        }
        mAnimator = ValueAnimator.ofFloat(mLevel, target);
        mAnimator.setDuration(getResources().getInteger(durationRes));
        mAnimator.setInterpolator(new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        mAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float value = (float) animation.getAnimatedValue();
                setLevel(value);
                if (target == 1f && value == 1f && !isPressed()) fadeTo(0f, R.integer.asn_motion_press_out);
            }
        });
        mAnimator.start();
    }

    private void setLevel(float level) {
        mLevel = level;
        int alpha = Math.round(Color.alpha(mColor) * level);
        mHighlight.setColor((mColor & 0x00FFFFFF) | (alpha << 24));
    }
}
