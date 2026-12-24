package com.asnproject.asnkbbi.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.asnproject.asnkbbi.R;
import com.asnproject.asnkbbi.data.Dictionary;
import com.asnproject.asnkbbi.data.Word;
import com.asnproject.asnkbbi.util.Motion;
import com.asnproject.asnkbbi.util.ResultFormatter;
import com.asnproject.asnkbbi.util.SpeakerIconSpan;

import java.util.List;

public class WordAdapter extends ArrayAdapter<Word>
        implements Dictionary.SearchResultListener {
    private static final int ICON_SIZE_DP = 20;
    private static final float TAP_ALPHA = 0.5f;
    private static final int FORMAT_CACHE_SIZE = 64;

    private Word mSizingWord;
    private int mSizingHeight = -1;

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
    private CharSequence format(String text) {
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

    @Override
    public View getView(int pos, View convertView, ViewGroup parent) {
        View row = convertView;
        RowHolder holder;

        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(mResId, parent, false);

            holder = new RowHolder();
            holder.wordTextView = row.findViewById(R.id.text_item_word);
            holder.bodyTextView = row.findViewById(R.id.text_item_body);
            final RowHolder created = holder;
            holder.wordTextView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.fadeIn(v, TAP_ALPHA);
                    if (mSpeakListener != null) mSpeakListener.onSpeak(created.word);
                }
            });
            row.setTag(holder);
        } else {
            holder = (RowHolder) row.getTag();
        }

        final Word w = getItem(pos);
        if (w != null) {
            if (holder.word != w) ((EntryRow) row).clearHighlight();
            ((EntryRow) row).setHeightOverride(w == mSizingWord ? mSizingHeight : -1);
            holder.word = w;
            holder.wordTextView.animate().cancel();
            holder.wordTextView.setAlpha(1f);
            holder.bodyTextView.animate().cancel();
            holder.bodyTextView.setAlpha(1f);
            holder.wordTextView.setText(withSpeakerIcon(w.getWord()));
            holder.bodyTextView.setText(format(w.getText()));
        }

        return row;
    }

    /** Tinggi sementara untuk baris {@code word} selama animasi; {@code null} mengakhirinya. */
    void setRowHeight(Word word, int height, ViewGroup list) {
        mSizingWord = word;
        mSizingHeight = height;
        for (int i = 0; i < list.getChildCount(); i++) {
            EntryRow row = (EntryRow) list.getChildAt(i);
            RowHolder holder = (RowHolder) row.getTag();
            row.setHeightOverride(holder.word == word ? height : -1);
        }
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
        Word word;
    }
}
