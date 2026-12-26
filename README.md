# Wireman Bend

A conduit bending calculator for electricians.

See the [PRD](PRD.md).

- `core/bend-engine`: the calculations. Pure Kotlin, with no Android, storage, network or billing code.
- `app`: the Android app. Free, offline, no permissions, no accounts.

## Test

Needs Java 17 or newer, plus the Android SDK for the app.

```powershell
.\gradlew.bat :core:bend-engine:test :app:testDebugUnitTest :app:lintDebug
```

The app tests save pictures of the screens in `app/build/screens`.

- `PrdExamplesTest`: runs the worked examples straight from PRD section 4.4
- `CrossCheckTest`: 1,400 cases from a separate Python calculator
- `GeometryTest`: "bends" a line at the marks and checks where it ends up
- `EngineTest`: input limits, bender placement, calibration and the angle helper
- `FieldToolsTest`: conduit fill against a published table, and the gap between parallel pipes

If a rule changes, raise `BendEngine.VERSION`, update the PRD examples and regenerate the cases with `tools/generate_cross_check.py`.

## Build the app

```powershell
.\gradlew.bat :app:assembleDebug
```

The test app is written to `app/build/outputs/apk/debug/app-debug.apk`.

Every release build runs `verifyReleasePrivacy`, which stops the build if the app asks for a permission, exposes another component, is debuggable or loses its backup rules.

When a library changes, record its fingerprint and review the change to `gradle/verification-metadata.xml`:

```powershell
.\gradlew.bat --write-verification-metadata sha256 :app:lintDebug :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :core:bend-engine:test
```

Before the first upload to Google Play, confirm the name with a trademark search and replace the placeholder `applicationId` in `app/build.gradle.kts`. It cannot be changed afterwards.
