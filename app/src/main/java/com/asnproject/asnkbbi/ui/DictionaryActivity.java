package com.asnproject.asnkbbi.ui;

import android.database.DataSetObserver;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.asnproject.asnkbbi.R;
import com.asnproject.asnkbbi.data.Dictionary;
import com.asnproject.asnkbbi.data.Word;
import com.asnproject.asnkbbi.util.Motion;
import com.asnproject.asnkbbi.util.Speaker;

import java.util.List;
import java.util.Locale;

public class DictionaryActivity extends AppCompatActivity
        implements AdapterView.OnItemClickListener, Dictionary.SearchResultListener,
        Dictionary.LoadListener, WordAdapter.OnSpeakListener {
    private static final Locale LOCALE_ID = Locale.forLanguageTag("id-ID");

    private Dictionary mDictionary;
    private WordAdapter mWAdapter;
    private Speaker mSpeaker;

    private TextView mMsgText;
    private EditText mKeywordText;
    private ListView mList;
    private RowExpander mExpander;
    private boolean mStarted = false;
    private boolean mKeyboardShown = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dictionary);

        mMsgText = findViewById(R.id.text_msg);

        mDictionary = Dictionary.getInstance(this);
        mDictionary.prepare();

        mWAdapter = new WordAdapter(this, R.layout.item_word, this);
        mDictionary.addSearchResultListener(mWAdapter);
        mDictionary.addSearchResultListener(this);
        mDictionary.setLoadListener(this);

        final ListView lv = findViewById(R.id.list_result);
        mList = lv;
        lv.setAdapter(mWAdapter);
        lv.setOnItemClickListener(this);
        Motion.snapSelector(this, lv.getSelector());
        mExpander = new RowExpander(lv, mWAdapter);

        mWAdapter.registerDataSetObserver(new DataSetObserver() {
            @Override
            public void onChanged() {
                if (mWAdapter.isEmpty()) lv.setVisibility(View.GONE);
                else Motion.show(lv);
            }

            @Override
            public void onInvalidated() {
                lv.setVisibility(View.GONE);
            }
        });

        final EditText keywordText = findViewById(R.id.edit_search_keyword);
        mKeywordText = keywordText;
        final View clearKeywordBtn = findViewById(R.id.clearKeywordButton);
        keywordText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                mDictionary.search(s.toString().trim());
                if (s.length() > 0) Motion.show(clearKeywordBtn);
                else clearKeywordBtn.setVisibility(View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        clearKeywordBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                keywordText.setText("");
            }
        });

        final View root = findViewById(R.id.root);
        if (savedInstanceState == null) {
            Motion.reveal(root, new Runnable() {
                @Override
                public void run() {
                    onRevealed(root);
                }
            });
        } else {
            onRevealed(root);
        }
    }

    /** Setelah layar terbuka: lepas latar splash (tanpa overdraw), siapkan suara dan keyboard. */
    private void onRevealed(View root) {
        if (isDestroyed()) return;
        getWindow().setBackgroundDrawable(new ColorDrawable(ContextCompat.getColor(this, R.color.asn_bg)));
        root.setBackground(null);
        mSpeaker = new Speaker(this);
        mStarted = true;
        mKeywordText.requestFocus();
        if (hasWindowFocus()) showKeyboard();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && mStarted) showKeyboard();
    }

    private void showKeyboard() {
        if (mKeyboardShown) return;
        mKeyboardShown = true;
        mKeywordText.post(new Runnable() {
            @Override
            public void run() {
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(mKeywordText, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    @Override
    public void onLoading() {
        mMsgText.setText(R.string.preparing);
        Motion.show(mMsgText);
    }

    @Override
    public void onLoadFailed(boolean storageFull, String detail) {
        String msg = getString(storageFull ? R.string.db_error_storage : R.string.db_error);
        if (detail != null && detail.length() > 0) msg += "\n" + getString(R.string.db_error_detail, detail);
        mMsgText.setText(msg);
        Motion.show(mMsgText);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        mDictionary.setLoadListener(null);
        mDictionary.removeSearchResultListener(mWAdapter);
        mDictionary.removeSearchResultListener(this);
        if (mSpeaker != null) mSpeaker.close();

        if (isFinishing()) mDictionary.close();
    }

    @Override
    public void onFound(List<Word> results) {
        mExpander.cancel();
        mList.setSelection(0);
        mMsgText.setVisibility(View.GONE);
    }

    @Override
    public void onNotFound(String keyword) {
        mExpander.cancel();
        mMsgText.setText(getString(R.string.not_found, keyword));
        Motion.show(mMsgText);
    }

    @Override
    public void onSpeak(Word word) {
        if (mSpeaker != null) mSpeaker.speak(word.getWord(), LOCALE_ID);
    }

    @Override
    public void onItemClick(AdapterView<?> adapterView, View view, int i, long l) {
        Word w = mWAdapter.getWord(i);
        if (w == null || !w.hasMore()) return;

        mExpander.toggle(w, i, view);
    }
}
