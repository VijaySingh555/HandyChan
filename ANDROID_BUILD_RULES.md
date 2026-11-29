# Android CI/build rule (use for future Android projects)

Use this proven project layout and GitHub Actions build pattern as a baseline.

## Repository layout
- The repository root must directly contain `settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`, and `app/build.gradle.kts` (not buried in an extra extracted folder).
- Set up Java 17 and pin the Gradle version explicitly in GitHub Actions.
- Check repository layout early in the workflow and fail with useful diagnostics.

## GitHub Actions build
- Checkout source.
- Set up Temurin JDK 17.
- Use `gradle/actions/setup-gradle` with an explicit Gradle version (e.g. 8.9).
- Support repository secrets for signing: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- Decode the keystore to a runner-temp path, strip whitespace/data-URI prefixes, and validate it with `keytool` before release builds.
- If secrets are missing or invalid, emit a warning and build a debug APK instead of failing the workflow.
- Build with `gradle --no-daemon assembleRelease` when signing validates; otherwise `assembleDebug`.
- Copy APK to a predictable named file and upload via `actions/upload-artifact@v4`.

## Gradle
- Use Android Gradle Plugin/Kotlin plugin versions compatible with the selected Gradle/JDK setup.
- Configure release signing from environment variables only; do not commit keystores or passwords.
- Configure Java/Kotlin targets consistently (Java 17 / JVM 17 for this baseline).
- Avoid forcing release signing configuration when secrets are absent; the CI debug fallback should remain buildable.
- Keep the workflow, app Gradle signing configuration, secret names, and artifact path in sync.

## Before claiming a build is successful
- Do not claim CI has passed unless the APK was actually built.
- Inspect Actions logs/artifacts or build locally in a verified environment.
- Make the workflow's output filename and artifact name explicit in documentation.
