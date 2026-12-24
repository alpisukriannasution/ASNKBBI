package com.asnproject.asnkbbi.data;

public class Word {
    private static final char HINT = '\uE005';
    private static final String GAP = "\n\uE004";

    private final String mWord;
    private final String mBody;
    private final String mMore;
    private boolean mExpanded = false;

    public Word(String word, String body, String more) {
        mWord = word;
        mBody = body == null ? "" : body;
        mMore = (more == null || more.length() == 0) ? null : more;
    }

    public String getWord() {
        return mWord;
    }

    public boolean hasMore() {
        return mMore != null;
    }

    public boolean isExpanded() {
        return mExpanded;
    }

    public void toggleExpanded() {
        if (mMore != null) mExpanded = !mExpanded;
    }

    public String getText() {
        return getText(mExpanded);
    }

    public String getText(boolean expanded) {
        int cut = mBody.indexOf(HINT);
        if (mMore == null || cut < 0) return mBody;
        if (!expanded) return mBody.substring(0, cut) + GAP + mBody.substring(cut + 1);
        return mBody.substring(0, cut) + GAP + mMore;
    }
}
