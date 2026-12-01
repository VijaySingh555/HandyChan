# HandyChan

Unofficial, read-only Android reader for 4chan boards. Not affiliated with 4chan.

- Kotlin, Jetpack Compose (Material 3), minSdk 21, target 35
- Coil for images and GIFs, Media3 ExoPlayer for video and WebM, OkHttp for the public JSON API
- Mass download runs in a foreground service and writes to a folder you choose (Storage Access Framework), or to Pictures and Movies on Android 10 and newer

## Build

GitHub Actions builds the APK on every push to `main` (see `.github/workflows/build.yml`).

Signed release builds need four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
With no secrets present the workflow builds a debug APK instead.

## Notes

- 4chan's API asks for at most one request per second. The client spaces requests accordingly.
- Board categories are kept in `data/Categories.kt` because `boards.json` has none.
