package com.asnproject.asnkbbi.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.asnproject.asnkbbi.R;
import com.asnproject.asnkbbi.data.Dictionary;
import com.asnproject.asnkbbi.data.Word;
import com.asnproject.asnkbbi.util.ResultFormatter;
import com.asnproject.asnkbbi.util.SpeakerIconSpan;

import java.util.List;

public class WordAdapter extends ArrayAdapter<Word>
        implements Dictionary.SearchResultListener {
    private static final int ICON_SIZE_DP = 20;
    private static final float TAP_SCALE = 0.97f;
    private static final float TAP_ALPHA = 0.7f;
    private static final int FORMAT_CACHE_SIZE = 64;
    private static final long TAP_IN_MS = 100;
    private static final long TAP_OUT_MS = 150;

    public interface OnSpeakListener {
        void onSpeak(Word word);
    }

    private final int mResId;
    private final Drawable mIcon;
    private final OnSpeakListener mSpeakListener;
    private final LruCache<String, CharSequence> mFormatCache = new LruCache<>(FORMAT_CACHE_SIZE);

    public WordAdapter(Context context, int resId, OnSpeakListener speakListener) {
        super(context, resId);
        mResId = resId;
        mSpeakListener = speakListener;
        float density = context.getResources().getDisplayMetrics().density;
        int size = Math.round(ICON_SIZE_DP * density);
        mIcon = ContextCompat.getDrawable(context, R.drawable.asn_ic_volume_up);
        if (mIcon != null) mIcon.setBounds(0, 0, size, size);
    }

    /** Teks entri terformat; hasilnya di-cache agar menggulir dan membuka entri tetap ringan. */
    CharSequence format(String text) {
        CharSequence formatted = mFormatCache.get(text);
        if (formatted == null) {
            formatted = ResultFormatter.format(getContext(), text);
            mFormatCache.put(text, formatted);
        }
        return formatted;
    }

    private CharSequence withSpeakerIcon(String word) {
        if (mIcon == null) return word;
        SpannableStringBuilder sb = new SpannableStringBuilder(word);
        sb.append('\u00A0');
        sb.append('\u00A0');
        sb.setSpan(new SpeakerIconSpan(mIcon), sb.length() - 1, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private static void playSpeakFeedback(final TextView v) {
        v.animate().cancel();
        v.setPivotX(0f);
        v.setPivotY(v.getHeight() / 2f);
        v.animate()
                .scaleX(TAP_SCALE).scaleY(TAP_SCALE).alpha(TAP_ALPHA)
                .setDuration(TAP_IN_MS)
                .setInterpolator(AnimationUtils.loadInterpolator(v.getContext(), R.interpolator.asn_ease_standard))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        v.animate()
                                .scaleX(1f).scaleY(1f).alpha(1f)
                                .setDuration(TAP_OUT_MS)
                                .setInterpolator(AnimationUtils.loadInterpolator(v.getContext(), R.interpolator.asn_ease_standard))
                                .start();
                    }
                })
                .start();
    }

    private static void resetSpeakFeedback(TextView v) {
        v.animate().cancel();
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setAlpha(1f);
    }

    @Override
    public View getView(int pos, View convertView, ViewGroup parent) {
        View row = convertView;
        RowHolder holder;

        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(mResId, parent, false);

            holder = new RowHolder();
            holder.wordTextView = row.findViewById(R.id.text_item_word);
            holder.bodyTextView = row.findViewById(R.id.text_item_body);
            row.setTag(holder);
        } else {
            holder = (RowHolder) row.getTag();
        }

        final Word w = getItem(pos);
        if (w != null) {
            resetSpeakFeedback(holder.wordTextView);
            holder.wordTextView.setText(withSpeakerIcon(w.getWord()));
            holder.wordTextView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playSpeakFeedback((TextView) v);
                    if (mSpeakListener != null) mSpeakListener.onSpeak(w);
                }
            });
            holder.bodyTextView.setTag(w);
            holder.bodyTextView.setText(format(w.getText()));

            ViewGroup.LayoutParams lp = holder.bodyTextView.getLayoutParams();
            if (lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                holder.bodyTextView.setLayoutParams(lp);
            }
        }

        return row;
    }

    @Override
    public void onFound(List<Word> results) {
        setNotifyOnChange(false);
        clear();
        addAll(results);
        notifyDataSetChanged();
    }

    @Override
    public void onNotFound(String keyword) {
        setNotifyOnChange(false);
        clear();
        notifyDataSetChanged();
    }

    public Word getWord(int i) {
        if (i >= 0 && i < getCount()) {
            return getItem(i);
        }
        return null;
    }

    private static class RowHolder {
        TextView wordTextView;
        TextView bodyTextView;
    }
}
