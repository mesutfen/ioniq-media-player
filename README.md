# IONIQ Media Player — v0.1

Android telefon için HTTPS üzerinden doğrudan MP4 ve HLS (M3U8) yayın oynatıcı. Android 13 dahil API 26+ hedeflenmiştir. M3U kanal listesi, YouTube ve Android Auto video entegrasyonu bu ilk sürümde yoktur. Araç güvenlik sınırlamalarını değiştirmez. Uygulamayı sürüş sırasında kullanmayın.

GitHub Actions > APK Derle > ilgili çalışma > Artifacts > IONIQ-Media-Player-APK. ZIP içindeki app-debug.apk deneme sürümüdür. Kaynak kodu Java, oynatıcı AndroidX Media3. Uygulama yalnızca internet izni ister; reklam veya analiz SDK'sı içermez. Yalnızca izleme yetkiniz bulunan yayınları açın. HTTP adresleri güvenlik nedeniyle desteklenmez. Yayın adreslerinizi depoya eklemeyin.

Yerel derleme: JDK 17, Gradle 8.9, Android SDK 35 ile `gradle :app:assembleDebug`.
