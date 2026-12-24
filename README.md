<div align="center">

<img src="docs/icon.png" width="120" alt="Ikon ASN KBBI">

# ASN KBBI

**Kamus bahasa Indonesia luring untuk Android. Ketik sebagian kata, hasil langsung muncul tanpa koneksi internet.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Bahasa](https://img.shields.io/badge/Bahasa-Java-ED8B00?logo=openjdk&logoColor=white)
![Min SDK](https://img.shields.io/badge/Min%20SDK-API%2026%2B-27272A)
![Versi](https://img.shields.io/badge/Versi-1.5.1%20Final-27272A)
![Lisensi](https://img.shields.io/badge/Lisensi-Hak%20dicadangkan-lightgrey)

</div>

---

## 📖 Tentang Aplikasi

ASN KBBI adalah kamus bahasa Indonesia yang bekerja sepenuhnya di perangkat: 190.273 entri dikemas di dalam aplikasi, tanpa izin aplikasi dan tanpa `INTERNET`. Cocok untuk siapa saja yang perlu memeriksa arti, suku kata, pelafalan, atau bentuk baku sebuah kata dengan cepat, di mana pun, tanpa sinyal.

Aplikasi ini bagian dari **ASN Suite**, dikembangkan oleh Alpi Sukrian Nasution (ASN Project), dan merupakan *custom build* dari [Kamus-Inggris-Indonesia](https://github.com/abdularis/Kamus-Inggris-Indonesia) oleh abdularis; dari proyek asal hanya tata letak tampilan kamus yang dipakai. Atribusi lengkap ada di [LICENSES.md](LICENSES.md).

## ✨ Fitur Utama

- 🔎 **Pencarian langsung**: berdasarkan awalan, maksimum 30 hasil, diurutkan dari kata terpendek.
- 🔤 **Normalisasi kueri**: huruf besar/kecil dan diakritik diabaikan (`pêpêt` → `pepet`), tanda baca dibuang, tanda hubung dan angka dipertahankan; maksimum 40 karakter.
- 🔁 **Pencarian cadangan klitik**: bila tak ada kata berawalan yang cocok, partikel (`-lah`, `-kah`, `-pun`) dan pronomina (`-nya`, `-ku`, `-mu`) dilepas lalu dicari kembali (`bukunya` → `buku`).
- 📑 **Entri terstruktur**: suku kata, pelafalan, bentuk tidak baku, dan definisi bernomor; bagian *Contoh* dan *Turunan* dibuka dengan mengetuk entri.
- 🔊 **Ucapan kata**: lewat text-to-speech perangkat (`id-ID`, cadangan `en-US`); bila text-to-speech tidak tersedia, mengetuk kata tidak menghasilkan suara.
- 🌑 **Tema gelap**: satu tampilan gelap netral, tidak mengikuti tema perangkat.
- 🎞️ **Gerak ringan**: layar dibuka dengan *masked reveal*, lalu hanya pemudaran lembut. Mengikuti pengaturan sistem "hapus animasi".
- 📱 **Tata letak tablet** dan splash screen vektor beresolusi tinggi.

## 🛠️ Tech Stack & Arsitektur

| Kategori | Teknologi |
|---|---|
| Bahasa | Java 8 |
| UI | XML View, AppCompat (tema gelap), font Poppins (400 dan 600) |
| Arsitektur | Satu layar, tiga lapisan (UI, data, util); tanpa injeksi dependensi |
| Data | SQLite hanya-baca, dipasang sekali dari `res/raw/kbbi_db.bin` (gzip) |
| Asinkron | Satu thread latar dengan cache LRU 100 kueri |
| Suara | `TextToSpeech` Android |
| Build | Android Gradle Plugin 8.2.2, Gradle 8.5 |
| Dependensi | `androidx.appcompat:appcompat` 1.6.1; uji unit: `junit` 4.13.2 |

```
DictionaryActivity ──► Dictionary (singleton) ──► DbHelper
   │ WordAdapter            │ satu thread latar        └─ res/raw/kbbi_db.bin
   │ ResultFormatter        │ cache LRU 100 kueri         (didekompres sekali, atomik,
   └ Speaker (TTS)          └ SearchHelper                 lalu dibuka hanya-baca)
```

<details>
<summary>Peran kelas dan format database</summary>

| Kelas | Peran |
|---|---|
| `ui.DictionaryActivity` | Layar tunggal: pencarian, daftar hasil, pesan status, ucapan, buka/tutup entri |
| `ui.WordAdapter` | Daftar hasil; cache teks terformat |
| `data.Dictionary` | Akses database pada satu thread latar; hasil usang dibuang lewat nomor urut; cache LRU |
| `data.DbHelper` | Memasang `data.db` dari resource gzip dan membukanya |
| `data.SearchHelper` | Normalisasi kueri, batas atas awalan, kandidat akhiran |
| `data.Word` | Model entri: kata, isi ringkas, isi tambahan |
| `data.LoadError` | Penyebab kegagalan memuat database dan ringkasannya |
| `util.ResultFormatter` | Mengubah teks entri bertanda menjadi `Spannable` |
| `util.Speaker` | Pembungkus `TextToSpeech` |
| `util.Motion` | *Masked reveal*, pemudaran, dan penghormatan pada "hapus animasi" |
| `util.Fonts`, `CustomTypefaceSpan`, `HangingIndentSpan`, `SectionSpacingSpan`, `SpeakerIconSpan` | Tipografi dan tata letak teks |

Tabel `entries(id, word, key, len, body, more)` dengan indeks `idx_entries_key(key, len)`.

- `key`: kunci pencarian ternormalisasi; `word`: bentuk tampilan (`NULL` bila sama dengan `key`); `len`: panjang `key`.
- `body`: isi ringkas; `more`: *Contoh* dan *Turunan* (dapat `NULL`).
- Penanda gaya memakai karakter area pribadi Unicode: `U+E000`/`U+E001` tebal, `U+E002`/`U+E003` miring, `U+E004` pemisah bagian, `U+E005` titik potong isi ringkas/tambahan.

`tools/build_kbbi_db.py` membangun atau merapikan database gzip. Pembersihan otomatis membuang kurung kosong, tanda baca yatim, serta definisi, contoh, turunan, dan entri ganda.

```bash
python3 tools/build_kbbi_db.py --csv sumber.csv                                 # bangun dari CSV: kata, lema, pelafalan, makna, contoh, turunan
python3 tools/build_kbbi_db.py --polish app/src/main/res/raw/kbbi_db.bin       # rapikan basis data yang ada
```

</details>

## 🚀 Memulai

**Prasyarat**

- Android Studio versi terbaru yang mendukung AGP 8.2.2
- JDK 17
- Android SDK Platform 34 dan Build-Tools 34.0.0

**Langkah**

1. Clone repositori, lalu buka folder proyek di Android Studio. Tidak ada API key atau `local.properties` khusus selain lokasi SDK yang dibuat Android Studio.
2. Jalankan uji unit dan build lewat terminal, atau tekan **Run** di Android Studio:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug      # app/build/outputs/apk/debug/ASN KBBI v1.5.1.apk
./gradlew assembleRelease    # R8 dan penyusutan resource aktif; tanda tangan rilis disediakan sendiri
```

Build gagal bila `kbbi_db.bin` hilang atau bukan gzip. Identitas aplikasi (nama, pengembang, perusahaan, suite, ID aplikasi) didefinisikan sekali di awal `app/build.gradle`. Workflow CI (`.github/workflows/build.yml`) menjalankan uji unit dan `assembleDebug` pada setiap *push*, lalu mengunggah APK debug. Keystore tidak disimpan di repositori.

## 🗂️ Struktur Proyek

<details>
<summary>Lihat Struktur Proyek</summary>

```
app/src/main/java/com/asnproject/asnkbbi/
├── data/    Dictionary, DbHelper, SearchHelper, Word, LoadError
├── ui/      DictionaryActivity, WordAdapter
└── util/    ResultFormatter, Speaker, Motion, Fonts, span teks
app/src/main/res/
├── raw/     kbbi_db.bin (database gzip, 190.273 entri)
├── font/    Poppins Regular dan SemiBold
├── values/  palet gelap, token ukuran, tipografi, gerak
└── drawable, layout, mipmap-*
app/src/test/   SearchHelperTest, WordTest, LoadErrorTest
docs/           ikon untuk README
tools/          build_kbbi_db.py
```

Resource memakai awalan `asn_` untuk token desain ASN Suite.

</details>

## 📄 Lisensi

Hak cipta © 2026 Alpi Sukrian Nasution, ASN Project. Seluruh hak dicadangkan; lisensi terbuka belum ditetapkan. Proyek asal dan komponen pihak ketiga (font Poppins, AndroidX) tetap berlisensi masing-masing. Rincian: [LICENSES.md](LICENSES.md).
