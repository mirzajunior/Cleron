# GGUF Skin Studio — Panduan Build APK di Android Studio

Project Kotlin Android (Jetpack Compose + NDK/CMake) ini dirancang untuk **mengimpor file `.gguf` besar (hingga ~2 GB)** dari penyimpanan HP menggunakan streaming buffer 1 MB (`ACTION_OPEN_DOCUMENT`), sehingga APK-nya tetap ringan dan tidak `OutOfMemoryError` saat menyalin model.

## Cara Mengaktifkan Engine AI Nyata (`stable-diffusion.cpp`)
Di dalam repo ini, file `app/src/main/cpp/CMakeLists.txt` otomatis mendeteksi folder `third_party/stable-diffusion.cpp`:

1. Clone `stable-diffusion.cpp` ke folder `app/src/main/cpp/third_party/`:
   ```bash
   mkdir -p app/src/main/cpp/third_party
   git clone --recursive https://github.com/leejet/stable-diffusion.cpp app/src/main/cpp/third_party/stable-diffusion.cpp
   ```
2. Buka folder `GGUF_SkinStudio_Kotlin/` di **Android Studio** (dengan **NDK** dan **CMake 3.22.1** terpasang lewat SDK Manager).
3. Klik **Sync Project with Gradle Files**, lalu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Install APK hasil build ke HP `arm64-v8a`, lalu import file `.gguf` seperti **`stable-diffusion-v1-5-Q4_0.gguf` (1.57 GB)** atau **`sd_turbo_q4_0.gguf` (~1.85 GB)** dari penyimpanan HP.

## Catatan Jujur soal RAM
- File `.gguf` berukuran 1.5–2 GB tetap membutuhkan **RAM perangkat ≥ 4 GB** (6–8 GB lebih aman) saat inferensi karena OS Android, runtime, dan aktivasi VAE juga memakai RAM.
- Jika belum meng-clone `third_party/stable-diffusion.cpp`, project tetap bisa di-compile sebagai **validator header GGUF & loader streaming** tanpa crash.
