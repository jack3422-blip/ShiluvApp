# Shiluv Android app

WebView wrapper for https://shiluv-home.onrender.com. Data and logic live on the server, so website updates show up in the app without rebuilding the APK.

- Download: Releases -> latest -> shiluv.apk
- Build: GitHub Actions (.github/workflows/build.yml), debug-signed APK for direct install
- Change URL: START_URL in app/build.gradle.kts
