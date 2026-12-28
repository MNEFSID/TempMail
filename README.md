# TempMail Android

Aplikasi Android native untuk membuat temporary email dan membaca inbox menggunakan Mail.tm API.

## Build APK dari GitHub

1. Upload semua isi repository ke GitHub.
2. Pastikan branch utama bernama `main` atau `master`.
3. Buka tab **Actions**.
4. Pilih workflow **Build TempMail APK**.
5. Klik **Run workflow** (atau workflow otomatis berjalan setelah push).
6. Setelah selesai, buka hasil workflow dan unduh artifact `TempMail-debug-apk`.
7. Ekstrak ZIP artifact, lalu install `app-debug.apk` di Android.

## Build lokal

Memerlukan JDK 17 dan Gradle 8.9+:
```bash
gradle assembleDebug
```

APK berada di:
`app/build/outputs/apk/debug/app-debug.apk`

## Catatan

- Aplikasi melakukan request HTTPS langsung dari Android native; tidak memakai WebView dan tidak terkena aturan CORS browser.
- Memerlukan koneksi internet.
- Bergantung pada ketersediaan dan kebijakan Mail.tm API.
- Email sementara bersifat publik/kurang privat. Jangan gunakan untuk akun penting, OTP sensitif, atau data rahasia.
- Ini adalah debug APK untuk pengujian. Untuk distribusi publik, buat release build dan tandatangani APK/AAB dengan keystore milikmu.
