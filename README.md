<div align="center">

# 🎬 Jelajah Rasa

### Temukan Film Sesuai Suasana Hatimu

Aplikasi rekomendasi film berbasis suasana hati yang membantu pengguna menemukan, menjelajahi, dan mengelola film sesuai perasaan mereka.

<br>

![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)
![TMDB](https://img.shields.io/badge/API-TMDB-01B4E4?style=for-the-badge&logo=themoviedatabase&logoColor=white)

<br>

**[Unduh Aplikasi](https://github.com/azuradera/jelajahrasa/releases) · [Fitur](#-fitur-utama) · [Teknologi](#-teknologi-yang-digunakan)**

</div>

---

## ✨ Tentang Aplikasi

**Jelajah Rasa** merupakan aplikasi Android yang dikembangkan untuk memberikan pengalaman menemukan film berdasarkan suasana hati pengguna.

Berbeda dari aplikasi pencarian film biasa, Jelajah Rasa menghadirkan enam kategori suasana hati sebagai pendekatan dalam menemukan rekomendasi film.

Aplikasi ini juga menyediakan fitur pengelolaan koleksi pribadi serta sinkronisasi data agar koleksi film pengguna dapat diakses kembali melalui akun mereka.

## 🎭 Kategori Suasana Hati

| Suasana Hati | Deskripsi |
|---|---|
| 😊 Bahagia | Film untuk menemani suasana hati yang menyenangkan. |
| 🌧️ Sedih | Film dengan cerita emosional dan menyentuh. |
| ⚡ Bersemangat | Film yang membangkitkan semangat dan energi. |
| 🔥 Tegang | Film dengan ketegangan dan konflik yang menarik. |
| 💗 Romantis | Film dengan kisah cinta dan hubungan emosional. |
| 🔍 Penasaran | Film dengan misteri dan cerita penuh kejutan. |

## 🚀 Fitur Utama

### 🎞️ Rekomendasi Film
- Rekomendasi film berdasarkan enam kategori suasana hati.
- Menampilkan informasi dan poster film.
- Memuat informasi rating, genre, tanggal rilis, dan sinopsis.

### 🔎 Jelajah Film
- Menjelajahi berbagai film.
- Pencarian film.
- Penyaringan berdasarkan kategori dan genre.
- Melihat detail informasi film.

### 📚 Koleksi Pribadi
- Ingin Ditonton.
- Sudah Ditonton.
- Favorit.
- Pengelolaan koleksi secara individual.
- Pemilihan dan pengelolaan beberapa film sekaligus.

### ☁️ Sinkronisasi Cloud
- Registrasi dan login pengguna.
- Penyimpanan koleksi berdasarkan akun.
- Sinkronisasi menggunakan Cloud Firestore.
- Penyimpanan lokal menggunakan Room Database.

### 🎨 Tampilan Aplikasi
- Light Theme dan Dark Theme.
- Desain antarmuka berbasis Material Design.
- Identitas warna yang konsisten.
- Antarmuka yang menyesuaikan ukuran layar.

---

## 📸 Dokumentasi Tampilan

Berikut merupakan dokumentasi antarmuka aplikasi Jelajah Rasa.

> Tambahkan screenshot aplikasi ke folder `docs/screenshots/`, kemudian gunakan gambar-gambar tersebut pada bagian ini.

| Beranda | Jelajah |
|---|---|
| ![Beranda](docs/screenshots/home.jpg) | ![Jelajah](docs/screenshots/explore.jpg) |

| Detail Film | Koleksi |
|---|---|
| ![Detail Film](docs/screenshots/detail.jpg) | ![Koleksi](docs/screenshots/collection.jpg) |

| Login | Profil |
|---|---|
| ![Login](docs/screenshots/login.jpg) | ![Profil](docs/screenshots/profile.jpg) |

---

## 🛠️ Teknologi yang Digunakan

| Teknologi | Penggunaan |
|---|---|
| Kotlin | Bahasa pemrograman utama |
| XML | Perancangan antarmuka |
| Material Design | Komponen dan desain UI |
| MVVM | Arsitektur aplikasi |
| TMDB API | Sumber informasi film |
| Firebase Authentication | Autentikasi pengguna |
| Cloud Firestore | Penyimpanan dan sinkronisasi cloud |
| Room Database | Penyimpanan lokal |
| Retrofit | Komunikasi dengan API |
| Glide | Pemuatan gambar film |
| Coroutines | Pemrosesan asinkron |
| Android Studio | Lingkungan pengembangan |

## 🏗️ Arsitektur Aplikasi

Jelajah Rasa menggunakan pola arsitektur **Model-View-ViewModel (MVVM)** untuk memisahkan tampilan, pengelolaan data, dan logika aplikasi.

Secara umum, struktur aplikasi terdiri dari:

- **View:** Activity, Fragment, dan komponen antarmuka.
- **ViewModel:** Mengelola state dan logika presentasi.
- **Repository:** Mengatur sumber dan pengambilan data.
- **Data Source:** TMDB API, Firebase, dan Room Database.

## 📥 Unduh Aplikasi

Versi aplikasi yang telah dirilis dapat diunduh melalui GitHub Releases.

<div align="center">

### Jelajah Rasa v1.0.0

**[⬇️ DOWNLOAD APK](https://github.com/azuradera/jelajahrasa/releases/tag/v1.0.0)**

Android · Signed APK

</div>

### Persyaratan Perangkat
- Sistem operasi: Android 8.1 Oreo atau lebih baru.
- Koneksi internet diperlukan untuk mengakses layanan API dan sinkronisasi cloud.

## ⚙️ Instalasi dan Pengembangan

Jika ingin menjalankan proyek secara lokal:

1. Clone repository:

   ```bash
   https://github.com/azuradera/jelajahrasa.git
   ```

2. Buka proyek menggunakan Android Studio.

3. Siapkan konfigurasi Firebase dan tempatkan file `google-services.json` pada direktori `app/`.

4. Konfigurasikan TMDB Access Token sesuai pengaturan proyek melalui `local.properties`.

5. Sinkronkan Gradle.

6. Jalankan aplikasi melalui Android Studio.

**Catatan:** Jangan mengunggah kredensial pribadi, token API rahasia, password, atau file keystore ke repository publik.

---

## 👨‍💻 Pengembang

**Nama:** [Bayu Samudera]  
**NIM:** [230170116]  
**Program Studi:** Informatika  
**Mata Kuliah:** PEMOGRAMAN MOBILE

## 📄 Lisensi

Proyek ini dikembangkan sebagai bagian dari tugas Ujian Akhir Semester (UAS) mata kuliah Mobile Programming.

Informasi film dan poster diperoleh melalui The Movie Database (TMDB).

<div align="center">

---

**Jelajah Rasa**

*Setiap suasana punya cerita, setiap cerita punya film.*

</div>
