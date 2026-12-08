package com.asnproject.asnkbbi.util;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

public class Speaker implements TextToSpeech.OnInitListener {
    private TextToSpeech mTTS;
    private boolean mReady = false;

    public Speaker(Context context) {
        mTTS = new TextToSpeech(context.getApplicationContext(), this);
    }

    @Override
    public void onInit(int status) {
        mReady = (status == TextToSpeech.SUCCESS);
    }

    public void speak(String text, Locale locale) {
        if (!mReady || mTTS == null || text == null || text.length() == 0) return;

        int result = mTTS.setLanguage(locale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            mTTS.setLanguage(Locale.US);
        }
        mTTS.speak(text, TextToSpeech.QUEUE_FLUSH, null, "asnkbbi-word");
    }

    public void close() {
        mReady = false;
        if (mTTS != null) {
            mTTS.stop();
            mTTS.shutdown();
            mTTS = null;
        }
    }
}
