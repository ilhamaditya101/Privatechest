# PrivateChest

Plugin private chest untuk Paper 1.20.1 / Java 17.

## Fitur
- `/privatechest claim 1` atau `/privatechest claim 2` saat melihat chest.
- `/privatechest delete` saat melihat chest yang ingin dilepas.
- Maksimal dua chest per pemain.
- Pemain lain tidak dapat membuka atau menghancurkan chest yang diklaim.
- Proteksi perpindahan item hopper dan ledakan.
- Pesan dapat diedit di `plugins/PrivateChest/messages.yml`.
- Data claim tersimpan di `plugins/PrivateChest/data.yml`.

## Build dengan GitHub Actions
1. Buat repository GitHub baru.
2. Upload seluruh isi folder project ini ke repository.
3. Push ke branch `main` atau `master`.
4. Buka tab **Actions** dan tunggu workflow selesai.
5. Buka hasil run yang sukses, lalu unduh artifact **PrivateChest**.
6. Masukkan JAR ke folder `plugins` server Paper 1.20.1, lalu restart.

Build lokal: `mvn clean package`

## Catatan
Argumen `1` dan `2` dipakai sebagai nomor slot pada perintah. Setiap pemain dibatasi maksimal dua claim. Chest yang di-claim disimpan berdasarkan world dan koordinat.
