package com.asnproject.asnkbbi.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class Dictionary {
    public static final int MAX_RESULT_LIMIT = 30;

    private static final int CACHE_SIZE = 100;
    private static final String TAG = "AsnKbbiDict";
    /** Setelah gagal membuka, jangan menyalin ulang database pada setiap ketikan. */
    private static final long RETRY_COOLDOWN_MS = 4000;
    private static final String SQL_PREFIX =
            "SELECT id, COALESCE(word, key), body, more FROM entries WHERE id IN ("
                    + "SELECT id FROM entries WHERE key >= ? AND key < ? ORDER BY len, key LIMIT "
                    + MAX_RESULT_LIMIT + ") ORDER BY len, key, id";

    private static final String SQL_EXACT =
            "SELECT id, COALESCE(word, key), body, more FROM entries WHERE key = ? ORDER BY id LIMIT 5";

    private final DbHelper mOpenHelper;

    private volatile SQLiteDatabase mDb = null;

    private long mFailedAt = 0;
    private boolean mFailedNoSpace = false;
    private String mFailedDetail = "";

    private final List<SearchResultListener> mSearchListener;
    private LoadListener mLoadListener;

    private static Dictionary instance = null;

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor mWorker = new ThreadPoolExecutor(0, 1, 20, TimeUnit.SECONDS,
            new LinkedBlockingQueue<Runnable>(), new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "dictionary-worker");
                    t.setDaemon(true);
                    return t;
                }
            });

    private final AtomicInteger mSeq = new AtomicInteger();

    private final Map<String, List<Word>> mLastResults =
            new LinkedHashMap<String, List<Word>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Word>> eldest) {
                    return size() > CACHE_SIZE;
                }
            };

    public static synchronized Dictionary getInstance(Context context) {
        if (instance == null)
            instance = new Dictionary(context);
        return instance;
    }

    private Dictionary(Context context) {
        mOpenHelper = new DbHelper(context.getApplicationContext());
        mSearchListener = new ArrayList<SearchResultListener>();
    }

    private synchronized boolean ensureOpen() {
        if (mDb != null) return true;
        if (mFailedAt != 0 && SystemClock.elapsedRealtime() - mFailedAt < RETRY_COOLDOWN_MS) {
            return false;
        }
        try {
            mDb = mOpenHelper.open();
            mFailedAt = 0;
            return true;
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "Kamus gagal dibuka", e);
            mDb = null;
            mFailedAt = SystemClock.elapsedRealtime();
            mFailedNoSpace = LoadError.isNoSpace(e);
            mFailedDetail = LoadError.describe(e);
            return false;
        }
    }

    private synchronized boolean failedNoSpace() {
        return mFailedNoSpace;
    }

    private synchronized String failedDetail() {
        return mFailedDetail;
    }

    public synchronized void close() {
        if (mDb != null) {
            mDb.close();
            mDb = null;
        }
    }

    /** Memasang dan membuka database lebih awal agar pencarian pertama tidak menunggu. */
    public void prepare() {
        if (mDb != null) return;
        mWorker.execute(new Runnable() {
            @Override
            public void run() {
                ensureOpen();
            }
        });
    }

    public void search(final String keyword) {
        final int seq = mSeq.incrementAndGet();

        final String key = SearchHelper.normalize(keyword);
        if (key.length() == 0) {
            callListener(keyword, new ArrayList<Word>(), keyword.length() == 0);
            return;
        }

        List<Word> cached = mLastResults.get(key);
        if (cached != null) {
            callListener(keyword, cached, false);
            return;
        }

        if (mDb == null && mLoadListener != null) mLoadListener.onLoading();

        mWorker.execute(new Runnable() {
            @Override
            public void run() {
                if (seq != mSeq.get()) return;

                if (!ensureOpen()) {
                    final boolean noSpace = failedNoSpace();
                    final String detail = failedDetail();
                    mMain.post(new Runnable() {
                        @Override
                        public void run() {
                            if (seq == mSeq.get() && mLoadListener != null) {
                                mLoadListener.onLoadFailed(noSpace, detail);
                            }
                        }
                    });
                    return;
                }

                List<Word> found;
                boolean failed = false;
                try {
                    found = query(key);
                } catch (RuntimeException e) {
                    found = new ArrayList<Word>();
                    failed = true;
                }
                final List<Word> result = found;
                final boolean cacheable = !failed;
                mMain.post(new Runnable() {
                    @Override
                    public void run() {
                        if (cacheable) mLastResults.put(key, result);
                        if (seq == mSeq.get()) callListener(keyword, result, false);
                    }
                });
            }
        });
    }

    private List<Word> query(String key) {
        List<Word> result = read(SQL_PREFIX, new String[]{key, SearchHelper.upperBound(key)});
        if (!result.isEmpty()) return result;

        for (String candidate : SearchHelper.fallbackCandidates(key)) {
            result = read(SQL_EXACT, new String[]{candidate});
            if (!result.isEmpty()) return result;
        }
        return result;
    }

    private List<Word> read(String sql, String[] args) {
        List<Word> out = new ArrayList<Word>();
        Cursor cursor = null;
        try {
            cursor = requireDb().rawQuery(sql, args);
            while (cursor.moveToNext()) {
                out.add(new Word(cursor.getString(1), cursor.getString(2), cursor.getString(3)));
            }
        } finally {
            if (cursor != null) cursor.close();
        }
        return out;
    }

    private SQLiteDatabase requireDb() {
        SQLiteDatabase db = mDb;
        if (db == null) throw new IllegalStateException("database closed");
        return db;
    }

    private void callListener(String keyword, List<Word> result, boolean cleared) {
        if (mSearchListener.isEmpty())
            return;

        List<SearchResultListener> listeners = new ArrayList<SearchResultListener>(mSearchListener);
        if (!cleared && result.isEmpty()) {
            for (SearchResultListener l : listeners)
                l.onNotFound(keyword);
        } else {
            for (SearchResultListener l : listeners)
                l.onFound(result);
        }
    }

    public void addSearchResultListener(SearchResultListener listener) {
        if (listener != null && !mSearchListener.contains(listener))
            mSearchListener.add(listener);
    }

    public void removeSearchResultListener(SearchResultListener listener) {
        mSearchListener.remove(listener);
    }

    public void setLoadListener(LoadListener listener) {
        mLoadListener = listener;
    }

    public interface LoadListener {
        void onLoading();

        /**
         * @param storageFull true hanya bila penyebabnya benar-benar penyimpanan penuh
         * @param detail      ringkasan teknis penyebab, untuk laporan bug
         */
        void onLoadFailed(boolean storageFull, String detail);
    }

    public interface SearchResultListener {
        void onFound(List<Word> results);
        void onNotFound(String keyword);
    }
}
