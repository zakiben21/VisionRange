# Build an installable VisionRange APK

## GitHub Actions (cloud, no Android Studio)
1. Create a new private GitHub repository, with default branch main.
2. Extract the ZIP. Upload its CONTENTS to the repository root (not a containing folder). Ensure the hidden `.github/workflows/build-apk.yml` file is included. If GitHub refuses a folder upload or omits hidden files, use Git locally or create that workflow file at the exact path in GitHub's web editor. GitHub Actions must be enabled for the repository.
3. Commit to main. Open the Actions tab, select Build VisionRange APK, and select Run workflow if the push did not trigger a run.
4. When a run succeeds, download VisionRange-APK from its Artifacts section. Extract the artifact ZIP; it contains VisionRange-v0.1-debug.apk.
5. Send the APK to your phone. Open it using your file manager, allow installation from that source if prompted, and grant the app camera permission. Install or update Google Play Services for AR if requested. Do not disable Play Protect.

The workflow uses JDK 17, Gradle 8.7, Android SDK 35 and the project's existing pinned Android Gradle Plugin and ARCore dependencies. It checks the debug APK signature before upload. It does not publish the app. Debug APK signing keys may change between cloud runs; uninstall an earlier build if Android rejects an update because of mismatched signatures (app data may be lost).

## Local build
Open this directory in Android Studio, install Android SDK 35, select JDK 17 and Gradle 8.7, then choose Build > Generate App Bundles or APKs > Generate APKs (menu label may vary). Or run `gradle assembleDebug` using an installed Gradle 8.7. The resulting APK is `app/build/outputs/apk/debug/app-debug.apk`.

## Status
This archive contains source and a cloud-build workflow, not a compiled APK. The workflow has not been executed here; Android compilation and hardware testing remain unverified. The prototype uses ARCore, not direct simultaneous stereo capture. A debug-signed APK is appropriate for personal testing, not production distribution.
