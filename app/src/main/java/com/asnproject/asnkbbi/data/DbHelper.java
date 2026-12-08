package com.asnproject.asnkbbi.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * Menyalin database kamus dari aset gzip ke penyimpanan aplikasi (sekali, secara atomik),
 * lalu membukanya hanya-baca. Berkas yang terpasang selalu diperiksa (tabel dapat dibaca)
 * sebelum dipakai; bila gagal, dipasang ulang satu kali.
 */
final class DbHelper {
    static final String DB_NAME = "data.db";

    private static final String TAG = "AsnKbbiDb";
    private static final String ASSET_DIR = "databases";
    private static final String ASSET_PATH = ASSET_DIR + "/data.db.gz";
    private static final int DB_VERSION = 1;
    private static final String PREFS = "asn_kbbi_db";
    private static final String KEY_VERSION = "version";
    private static final int BUFFER_SIZE = 64 * 1024;

    /** Urutan percobaan flag; sebagian ROM menolak kombinasi tertentu. */
    private static final int[] OPEN_FLAGS = {
            SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            SQLiteDatabase.OPEN_READONLY,
            SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS
    };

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
            return openVerified(file);
        } catch (RuntimeException first) {
            // Berkas rusak/terpotong (mis. proses dimatikan saat penyalinan lama): pasang ulang sekali.
            Log.w(TAG, "Database gagal dibuka, dipasang ulang", first);
            install(file, prefs);
            try {
                return openVerified(file);
            } catch (RuntimeException second) {
                Log.e(TAG, "Database tetap gagal dibuka setelah dipasang ulang", second);
                throw new IOException("Database tidak dapat dibuka", second);
            }
        }
    }

    private static SQLiteDatabase openVerified(File file) {
        RuntimeException last = null;
        for (int flags : OPEN_FLAGS) {
            SQLiteDatabase db = null;
            try {
                db = SQLiteDatabase.openDatabase(file.getPath(), null, flags);
                verify(db);
                return db;
            } catch (RuntimeException e) {
                last = e;
                Log.w(TAG, "Buka database gagal (flags=" + flags + ")", e);
                if (db != null) {
                    try {
                        db.close();
                    } catch (RuntimeException ignored) {
                        // tidak ada yang perlu dilakukan
                    }
                }
            }
        }
        throw last != null ? last : new SQLiteException("Tidak ada mode pembukaan yang berhasil");
    }

    /** Memastikan tabel entries benar-benar terbaca, bukan sekadar header berkas yang valid. */
    private static void verify(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT id FROM entries LIMIT 1", null);
        try {
            if (!c.moveToFirst()) throw new SQLiteException("Tabel entries kosong");
        } finally {
            c.close();
        }
    }

    private void install(File file, SharedPreferences prefs) throws IOException {
        File dir = file.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Tidak dapat membuat direktori database");
        }

        File tmp = new File(file.getPath() + ".tmp");
        try (InputStream in = new GZIPInputStream(
                new BufferedInputStream(openAsset(), BUFFER_SIZE), BUFFER_SIZE);
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[BUFFER_SIZE];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            out.getFD().sync();
        } catch (IOException e) {
            Log.e(TAG, "Gagal menyalin database dari aset", e);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }

        deleteQuietly(new File(file.getPath() + "-journal"));
        deleteQuietly(new File(file.getPath() + "-wal"));
        deleteQuietly(new File(file.getPath() + "-shm"));
        if (file.exists() && !file.delete()) {
            deleteQuietly(tmp);
            throw new IOException("Tidak dapat mengganti database lama");
        }
        if (!tmp.renameTo(file)) {
            deleteQuietly(tmp);
            throw new IOException("Tidak dapat memasang database");
        }
        prefs.edit().putInt(KEY_VERSION, DB_VERSION).apply();
    }

    /**
     * Membuka aset database. Bila nama baku tidak ditemukan, dicari berkas .gz lain di folder
     * aset yang sama; bila tetap tidak ada, galat menyertakan isi folder aset agar penyebabnya
     * (aset tidak ikut terkemas di APK) langsung terbaca pada kode galat.
     */
    private InputStream openAsset() throws IOException {
        AssetManager am = mContext.getAssets();
        try {
            return am.open(ASSET_PATH);
        } catch (FileNotFoundException first) {
            String[] names = null;
            try {
                names = am.list(ASSET_DIR);
            } catch (IOException ignored) {
                // daftar aset tidak tersedia; lanjut ke galat di bawah
            }
            if (names != null) {
                for (String name : names) {
                    if (name.endsWith(".gz")) {
                        Log.w(TAG, "Aset baku tidak ada, memakai " + name);
                        return am.open(ASSET_DIR + "/" + name);
                    }
                }
            }
            Log.e(TAG, "Aset database tidak ada di APK; isi " + ASSET_DIR + ": "
                    + (names == null ? "null" : java.util.Arrays.toString(names)), first);
            throw new FileNotFoundException(ASSET_PATH + " (APK tanpa aset: "
                    + (names == null ? "?" : String.valueOf(names.length)) + " berkas)");
        }
    }

    private static void deleteQuietly(File f) {
        //noinspection ResultOfMethodCallIgnored
        if (f.exists()) f.delete();
    }
}
