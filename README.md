# ASN KBBI

Kamus bahasa Indonesia luring untuk Android. Ketik sebagian kata, hasil langsung muncul tanpa koneksi internet. Bagian dari **ASN Suite**.

| | |
|---|---|
| Versi | 1.3.2 Final (versionCode 6) |
| Pengembang | Alpi Sukrian Nasution, ASN Project |
| ID aplikasi | `com.asnproject.asnkbbi` |
| Android | minimum 8.0 (API 26); compileSdk dan targetSdk 34 |
| Berkas APK | `ASN KBBI v1.3.2.apk` |
| Data | 190.273 entri (`app/src/main/res/raw/kbbi_db.bin`) |

ASN KBBI adalah *custom build* dari [Kamus-Inggris-Indonesia](https://github.com/abdularis/Kamus-Inggris-Indonesia) oleh abdularis; dari proyek asal hanya tata letak tampilan kamus yang dipakai. Atribusi lengkap ada di [LICENSES.md](LICENSES.md).

## Fitur

- **Pencarian langsung** berdasarkan awalan, maksimum 30 hasil, diurutkan dari kata terpendek.
- **Normalisasi kueri**: huruf besar/kecil dan diakritik diabaikan (`pêpêt` → `pepet`), tanda baca dibuang, tanda hubung dan angka dipertahankan; maksimum 40 karakter.
- **Pencarian cadangan klitik**: bila tak ada kata berawalan yang cocok, partikel (`-lah`, `-kah`, `-pun`) dan pronomina (`-nya`, `-ku`, `-mu`) dilepas lalu dicari kembali (`bukunya` → `buku`).
- **Entri terstruktur**: suku kata, pelafalan, bentuk tidak baku, dan definisi bernomor; bagian *Contoh* dan *Turunan* dibuka dengan mengetuk entri.
- **Ucapan kata** lewat text-to-speech perangkat (`id-ID`, cadangan `en-US`).
- **Tanpa izin aplikasi**, termasuk `INTERNET`.
- **Tampilan**: tema gelap, font Manrope, tata letak tablet, splash screen Android 12+. Umpan balik sentuh tanpa ripple: lapisan tipis pada baris hasil, serta pengecilan dan pemudaran ringan pada tombol dan ikon ucapan.

## Arsitektur

Satu layar, tiga lapisan, tanpa injeksi dependensi; satu-satunya dependensi runtime adalah AppCompat.

```
DictionaryActivity ──► Dictionary (singleton) ──► DbHelper
   │ WordAdapter            │ satu thread latar        └─ res/raw/kbbi_db.bin
   │ ResultFormatter        │ cache LRU 100 kueri         (didekompres sekali, atomik,
   └ Speaker (TTS)          └ SearchHelper                 lalu dibuka hanya-baca)
```

| Kelas | Peran |
|---|---|
| `ui.DictionaryActivity` | Layar tunggal: pencarian, daftar hasil, pesan status, ucapan, animasi buka/tutup entri |
| `ui.WordAdapter` | Daftar hasil; cache teks terformat |
| `data.Dictionary` | Akses database pada satu thread latar; hasil usang dibuang lewat nomor urut; cache LRU |
| `data.DbHelper` | Memasang `data.db` dari aset gzip dan membukanya |
| `data.SearchHelper` | Normalisasi kueri, batas atas awalan, kandidat akhiran |
| `data.Word` | Model entri: kata, isi ringkas, isi tambahan |
| `util.ResultFormatter` | Mengubah teks entri bertanda menjadi `Spannable` |
| `util.Speaker` | Pembungkus `TextToSpeech` |
| `util.Fonts`, `CustomTypefaceSpan`, `HangingIndentSpan`, `SectionSpacingSpan`, `SpeakerIconSpan` | Tipografi dan tata letak teks |

## Format database

Tabel `entries(id, word, key, len, body, more)` dengan indeks `idx_entries_key(key, len)`.

- `key`: kunci pencarian ternormalisasi; `word`: bentuk tampilan (`NULL` bila sama dengan `key`); `len`: panjang `key`.
- `body`: isi ringkas; `more`: *Contoh* dan *Turunan* (dapat `NULL`).
- Penanda gaya memakai karakter area pribadi Unicode: `U+E000`/`U+E001` tebal, `U+E002`/`U+E003` miring, `U+E004` pemisah bagian, `U+E005` titik potong isi ringkas/tambahan.

`tools/build_kbbi_db.py` membangun atau merapikan database gzip (`kbbi_db.bin`). Pembersihan otomatis membuang kurung kosong, tanda baca yatim, serta definisi, contoh, turunan, dan entri ganda.

```bash
python3 tools/build_kbbi_db.py --csv sumber.csv        # bangun dari CSV: kata, lema, pelafalan, makna, contoh, turunan
python3 tools/build_kbbi_db.py --polish kbbi_db.bin    # rapikan basis data yang ada
```

## Build

Prasyarat: JDK 17 dan Android SDK Platform 34 (Build-Tools 34.0.0).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug     # app/build/outputs/apk/debug/ASN KBBI v1.3.2.apk
./gradlew assembleRelease   # R8 dan penyusutan resource aktif; tanda tangan rilis disediakan sendiri
```

| Komponen | Versi |
|---|---|
| Java (source/target) | 8 |
| Android Gradle Plugin / Gradle | 8.2.2 / 8.5 |
| `androidx.appcompat:appcompat` | 1.6.1 |
| `junit:junit` (uji unit) | 4.13.2 |

Identitas build (nama, pengembang, perusahaan, suite, ID aplikasi) didefinisikan sekali di awal `app/build.gradle` dan dipakai untuk `namespace`, `applicationId`, nama APK, dan `<meta-data>` manifest. Workflow CI (`.github/workflows/build.yml`) menjalankan uji unit dan `assembleDebug` pada setiap *push*, lalu mengunggah APK debug. Keystore tidak disimpan di repositori.

## Struktur proyek

```
app/src/main/java/com/asnproject/asnkbbi/{data,ui,util}
app/src/main/res/raw/            kbbi_db.bin (database gzip)
app/src/main/res/                anim, animator, drawable, font, interpolator, layout, mipmap-anydpi, values*
app/src/test/                    SearchHelperTest, WordTest
tools/build_kbbi_db.py
```

Resource memakai awalan `asn_` untuk token desain ASN Suite. Font Manrope (OFL-1.1) dibundel sebagai tiga berkas statis (bobot 400, 600, 700).

## Riwayat perubahan

**1.3.2 Final**
- Perbaikan: pesan "Kamus gagal dibuka… (Kode: FileNotFoundException:databases/data.db.gz)" saat mengetik. Log CI membuktikan APK dibangun tanpa `assets/databases/data.db.gz` padahal berkas ada di sumber. Database gzip kini dikemas sebagai resource `res/raw/kbbi_db.bin` dan dibaca lewat `openRawResource`.
- Build gagal bila `kbbi_db.bin` hilang atau bukan gzip (`verifyDbAsset`), dan CI memeriksa bahwa APK debug memuat `res/raw/kbbi_db.bin`.

**1.3.1 Final**
- Perbaikan: pesan "Kamus gagal dibuka… ruang penyimpanan" muncul saat mengetik padahal ruang penyimpanan lega. Pemasangan dan pembukaan database kini diperiksa (tabel `entries` harus terbaca), mencoba beberapa mode buka, memasang ulang otomatis bila berkas rusak, dan tidak lagi menyalin ulang 35 MB pada setiap ketikan setelah gagal.
- Pesan galat kini sesuai penyebabnya: pesan ruang penyimpanan hanya tampil bila penyimpanan benar-benar penuh (ENOSPC); selain itu ditampilkan kode penyebab teknis untuk laporan bug (juga tercatat di logcat dengan tag `AsnKbbiDb` dan `AsnKbbiDict`).
- Perbaikan: tombol hapus pencarian tidak lagi berlatar kotak bawaan tema (`ASN.IconButton` kini menimpa `android:background`).

## Batasan

Bila text-to-speech tidak tersedia, mengetuk kata tidak menghasilkan suara dan tidak ada pesan.

## Lisensi

Hak cipta © 2026 Alpi Sukrian Nasution, ASN Project. Seluruh hak dicadangkan; lisensi terbuka belum ditetapkan. Proyek asal dan komponen pihak ketiga tetap berlisensi masing-masing. Rincian: [LICENSES.md](LICENSES.md).
