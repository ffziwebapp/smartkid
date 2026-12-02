# SMARTKID – AI Personal Learning Manager & Coach

Aplikasi Android (Kotlin + Jetpack Compose) untuk membantu anak SMP membangun disiplin, mengatur jadwal, dan membentuk kebiasaan baik. Seluruh aplikasi berjalan **offline**, dan semua data hanya tersimpan di HP.

## Unduh & pasang APK

1. Buka tab **Releases** di repo ini (atau `https://github.com/ffziwebapp/smartkid/releases/latest`) dari HP anak.
2. Unduh file `SMARTKID-v1.0.x.apk`.
3. Buka file tersebut. Jika muncul peringatan, izinkan **"Instal aplikasi dari sumber ini"** untuk browser atau File Manager.
4. Ketuk **Instal**. Syaratnya Android 10 atau yang lebih baru.
5. Saat pertama kali dibuka: isi nama anak, minta orang tua membuat **PIN**, lalu tekan **Izinkan notifikasi** dan **Atur optimasi baterai**.

> Versi baru bisa dipasang langsung di atas versi lama, dan data tetap aman. Jangan uninstall dulu, karena uninstall akan menghapus semua data.

## Fitur tahap 1 (MVP)

| Fitur | Isi |
|---|---|
| Student Dashboard | Sapaan, tanggal & jam, progress hari ini, streak disiplin, target belajar, motivasi harian, daftar tugas & yang sudah selesai, pesan apresiasi dari orang tua |
| Daily Schedule Manager | 12 kategori, prioritas, jam mulai/selesai/durasi, pengulangan (sekali/harian/hari tertentu), deskripsi, status. Template hari sekolah & hari libur. Contoh jadwal 05.00–21.30 sudah terisi |
| Smart Notification | AlarmManager presisi + cadangan, heads-up, tombol **Selesai / Tunda 10 Menit / Lewati**, pengingat ulang sesuai prioritas (maks. 2×), dijadwalkan ulang setelah restart / ganti jam / ganti zona waktu, jaring pengaman WorkManager tiap 6 jam, panduan baterai per merek HP, tombol uji notifikasi |
| Habit Tracker | 7 kebiasaan bawaan (bisa ditambah), ceklis harian, streak, grafik 7 hari, kalender konsistensi bulanan |
| Parent Dashboard (PIN) | Ringkasan & grafik (persentase selesai, waktu belajar, konsistensi 30 hari, mata pelajaran terkuat/perlu ditingkatkan, kebiasaan), kelola jadwal, laporan harian/mingguan/bulanan yang bisa dibagikan ke WhatsApp, target belajar, apresiasi, kelola kebiasaan, ganti PIN, hapus semua data |

**Tahap 2 (berikutnya):** AI Learning Coach offline (bank soal adaptif), Academic Performance & TKA, English Daily Coach, Focus Timer (Pomodoro), XP & badge, dan Refleksi harian.

## Pengujian otomatis

Setiap push menjalankan dua workflow:

1. **Build APK** (`build-apk.yml`): 24 unit test (aturan jadwal, waktu alarm, statistik/streak, template, laporan, hash PIN), lalu APK release.
2. **Uji di emulator Android** (`emulator-test.yml`) di **Android 10 (API 29)** dan **Android 14 (API 34)**:
   - `UiSmokeTest`: onboarding → Home → Jadwal → Belajar → AI Coach → Profil → Pengaturan pengingat → Parent Mode (buat PIN) → Ringkasan/Jadwal/Laporan/Lainnya → tambah jadwal (dicek tersimpan di database).
   - `NotificationFlowTest`: notifikasi jadwal muncul tepat waktu (≤90 detik), memiliki tombol Selesai/Tunda/Lewati, status tersimpan setelah tombol ditekan, alarm tunda terpasang, dan pengingat ulang dibatalkan.
   - Uji sistem (`scripts/emulator-tests.sh`): notifikasi muncul saat **aplikasi ditutup**, setelah **HP restart** tanpa membuka aplikasi, dan saat **hemat baterai + Doze**.

Hasil terakhir: **semua lulus di Android 10 dan 14** (log tersimpan di branch `ci-emulator-api29` dan `ci-emulator-api34`).

Emulator tetap tidak bisa meniru pembatasan baterai khusus merek HP (Xiaomi/OPPO/vivo, dll.), jadi checklist di bawah tetap perlu dijalankan di HP anak.

## Checklist uji di HP (wajib dilakukan orang tua)

| # | Uji | Cara | Hasil yang diharapkan |
|---|---|---|---|
| 1 | Notifikasi saat aplikasi ditutup | Profil → Pengaturan pengingat → **Kirim notifikasi uji**, lalu tutup aplikasi dari daftar aplikasi terbaru | Notifikasi uji muncul ±1 menit kemudian |
| 2 | Notifikasi jadwal | Parent Mode → Jadwal → Tambah jadwal 3 menit dari sekarang (prioritas Tinggi), lalu tutup aplikasi | Notifikasi muncul tepat waktu di bagian atas layar |
| 3 | Tombol Selesai | Tekan **Selesai** pada notifikasi | Notifikasi hilang, dan tugas tercentang di Home |
| 4 | Tombol Tunda | Buat jadwal uji lagi, tekan **Tunda 10 Menit** | Notifikasi muncul lagi 10 menit kemudian |
| 5 | Tombol Lewati | Tekan **Lewati** | Notifikasi hilang, status "Dilewati" |
| 6 | Pengingat ulang | Biarkan notifikasi prioritas Tinggi tanpa ditekan | Muncul lagi 10 menit kemudian (maks. 2×) |
| 7 | Setelah restart | Buat jadwal 5 menit ke depan, restart HP, jangan buka aplikasi | Notifikasi tetap muncul |
| 8 | Battery saver | Aktifkan mode hemat baterai, ulangi uji 2 | Notifikasi tetap muncul (jika SMARTKID sudah "Tidak dibatasi") |
| 9 | Data tersimpan | Centang beberapa tugas, tutup & buka aplikasi | Progress tetap ada |

Jika uji 1, 2, 7, atau 8 gagal, buka **Profil → Pengaturan pengingat** dan ikuti panduan untuk merek HP Anda (Xiaomi, OPPO, vivo, Samsung, dll.).

## Privasi & keamanan

- Tidak ada akun, iklan, analitik, atau koneksi internet. Aplikasi tidak meminta izin INTERNET.
- Data tidak ikut backup cloud (`allowBackup=false`).
- PIN disimpan sebagai hash PBKDF2-SHA256 dengan salt acak, dan terkunci sementara setelah 5 kali salah.
- Tidak ada pengawasan tersembunyi, pembacaan pesan, atau pengumpulan data di luar jadwal & kebiasaan.
- Orang tua dapat menghapus seluruh data di Parent Mode → Lainnya.

## Struktur proyek

```
app/src/main/java/com/smartkid/app/
├── domain/        # model & logika murni (aturan jadwal, statistik, template, laporan) — diuji unit test
├── data/          # Room database, DataStore, repository
├── notification/  # AlarmScheduler, receiver (alarm, aksi notifikasi, boot/waktu), WorkManager, status baterai
├── security/      # PinHasher (PBKDF2)
└── ui/            # Jetpack Compose (Material 3): screens, components, theme, navigation, ViewModel
```

Arsitektur MVVM + Clean Architecture (domain tidak bergantung pada Android). Dependency injection manual melalui `AppContainer`.

## Build

Setiap push ke `main` menjalankan GitHub Actions (`.github/workflows/build-apk.yml`): unit test, build APK release bertanda tangan, lalu menerbitkan Release otomatis.

Build lokal (Android Studio Ladybug atau lebih baru, JDK 17):

```
./gradlew testDebugUnitTest assembleRelease
```

### Catatan kunci tanda tangan (keystore)

APK ditandatangani dengan `app/keystore/smartkid-release.jks`, kunci yang sama di setiap build agar pembaruan bisa dipasang tanpa uninstall. Karena repo ini publik, keystore tersebut juga publik. Ini cukup untuk aplikasi keluarga yang dipasang manual, tetapi **jangan dipakai untuk rilis Play Store**. Untuk kunci rahasia, simpan keystore baru di GitHub Secrets (`SMARTKID_KEYSTORE_PATH`, `SMARTKID_KEYSTORE_PASSWORD`, `SMARTKID_KEY_ALIAS`, `SMARTKID_KEY_PASSWORD`). Perlu diingat, mengganti kunci mengharuskan uninstall satu kali.
