# Kursus Kana untuk Android

Aplikasi ini menampilkan `../index.html` yang sama dengan web (WebView), ditambah notifikasi yang bisa dijawab langsung. Tampilan diubah di `index.html`, bukan di sini.

- Halaman dibaca dari HP: bawaan APK, atau unduhan terbaru dari GitHub Pages kalau nomor `app-version` di sana lebih tinggi. Jadi perubahan web tidak perlu APK baru. APK baru hanya perlu kalau isi folder ini berubah.
- Halaman dan aplikasi berhubungan lewat `window.KK` (kelas `Jembatan` di `MainActivity.java`) dan blok `PENGINGAT` di `index.html`.
- `Rencana.java`: jam berikutnya dan pemilihan isi (diuji di `RencanaTest`). `Notif.java`: tampilan dan tombol notifikasi. `Jadwal.java`: alarm. `Simpan.java`: data sementara.
- Pengingat terjadwal tetap muncul setelah target XP tercapai, kecuali `set.h` = 0 (`Notif.diam`). `Jadwal.java` mencatat jam tiap alarm di `alarm`; yang lewat lebih dari 2 menit tanpa sampai dipindah ke `lolos` dan ditampilkan halaman Pengingat. Di HP Xiaomi/POCO penyebabnya biasanya Mulai otomatis yang mati.
- Nomor versi aplikasi mengikuti `app-version` di `index.html`.

## Membuat APK

Perlu JDK 17 atau lebih baru, Gradle 8.9 atau lebih baru, dan Android SDK 35.

```bash
KK_KEYSTORE=/lokasi/kursuskana.jks KK_PASS=sandi gradle testDebugUnitTest assembleRelease
```

Hasil: `app/build/outputs/apk/release/app-release.apk`. Pakai kunci yang sama setiap kali, kalau tidak HP menolak memperbarui aplikasi yang sudah terpasang. Kunci tidak disimpan di repo ini karena repo ini publik.

## Pengingat malam (sejak .153)

- `Telepon.java`, `TeleponActivity.java`: Panggilan dari Sensei. Berdering 45 detik, sekali semalam, juga setelah target XP tercapai kecuali `set.h` = 0. "Nanti" menelepon lagi 30 menit kemudian.
- `Sekarat.java`: hitung mundur ke tengah malam, hanya kalau target belum tercapai dan Sensei tidak diangkat.
- Pesan Tama ada di `Rencana.TAMA`; makin merajuk kalau pengingat tidak dijawab berturut-turut.
- `res/raw/*.ogg` adalah melodi buatan sendiri. Bunyi kanal notifikasi tidak bisa diubah setelah terpasang: bunyi baru perlu id kanal baru.
