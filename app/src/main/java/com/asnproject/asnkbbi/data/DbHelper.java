package com.asnproject.asnkbbi.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.GZIPInputStream;

/**
 * Menyalin database kamus dari aset gzip ke penyimpanan aplikasi (sekali, secara atomik),
 * lalu membukanya hanya-baca.
 */
final class DbHelper {
    static final String DB_NAME = "data.db";

    private static final String ASSET_PATH = "databases/data.db.gz";
    private static final int DB_VERSION = 1;
    private static final String PREFS = "asn_kbbi_db";
    private static final String KEY_VERSION = "version";
    private static final int BUFFER_SIZE = 64 * 1024;

    private final Context mContext;

    DbHelper(Context context) {
        mContext = context.getApplicationContext();
    }

    SQLiteDatabase open() throws IOException {
        File file = mContext.getDatabasePath(DB_NAME);
        SharedPreferences prefs = mContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (!file.exists() || prefs.getInt(KEY_VERSION, 0) != DB_VERSION) {
            install(file, prefs);
        }
        try {
            return openReadOnly(file);
        } catch (SQLiteException e) {
            // Berkas rusak (mis. penyimpanan penuh saat penyalinan lama): pasang ulang sekali.
            install(file, prefs);
            return openReadOnly(file);
        }
    }

    private static SQLiteDatabase openReadOnly(File file) {
        return SQLiteDatabase.openDatabase(file.getPath(), null,
                SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }

    private void install(File file, SharedPreferences prefs) throws IOException {
        File dir = file.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Tidak dapat membuat direktori database");
        }

        File tmp = new File(file.getPath() + ".tmp");
        try (InputStream in = new GZIPInputStream(
                new BufferedInputStream(mContext.getAssets().open(ASSET_PATH), BUFFER_SIZE), BUFFER_SIZE);
             OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[BUFFER_SIZE];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }

        if (file.exists() && !file.delete()) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("Tidak dapat mengganti database lama");
        }
        if (!tmp.renameTo(file)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("Tidak dapat memasang database");
        }
        prefs.edit().putInt(KEY_VERSION, DB_VERSION).apply();
    }
}
