# VisionRange 0.1 — Android distance-estimation prototype

A native Java Android Studio project for the original Realme GT Neo and other ARCore phones. No model weights or server required. Google Play Services for AR may require installation/update and internet access for setup. The application itself contains no networking code.

## Build and install
1. Install Android Studio, JDK 17 and Android SDK Platform 35 using SDK Manager.
2. Extract the archive, open the `VisionRange` folder in Android Studio and sync Gradle. This project pins Android Gradle Plugin 8.6.1 and ARCore 1.49.0. Use Gradle 8.7 and JDK 17. The Gradle wrapper is not bundled; if Android Studio requests a Gradle distribution, select a locally installed Gradle 8.7 or generate a wrapper by running `gradle wrapper --gradle-version 8.7` in this folder with Gradle installed.
3. On the phone, enable Developer options and USB debugging. Connect by USB and approve debugging.
4. Select your phone in Android Studio and press Run. Alternatively, after creating a wrapper, use `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). The APK is `app/build/outputs/apk/debug/app-debug.apk` after a successful build.
5. Grant camera permission and install/update Google Play Services for AR if prompted. For unsupported devices or firmware the camera report can still be viewed, but range measurement is unavailable.

## Use
- Point at a stationary, opaque, textured object in good light. Move the phone gently sideways to initialize tracking/depth, then hold steady.
- Tap the visible target or use Center. The reticle marks a *screen location*, not a tracked object; if you move the phone it may point at a different surface.
- The app takes ARCore depth hit-test distances along the selected ray in metres; it does not confuse optical-axis Z with radial distance. It samples at up to 8 Hz and uses a short median filter with median absolute deviation (MAD) as a stability indicator. This is not a calibrated confidence interval. Moving targets, stale depth estimates, glass, shiny/dark surfaces, weak texture and edges can yield wrong distances even with low MAD.
- A range appears after 3 valid samples. The history resets on target/mode changes, missing data or abrupt changes. The algorithm does not promise a physically accurate measurement; ARCore can reproject earlier depth and successive camera frames need not carry independent depth estimates.
- Plane fallback is off by default; enable only to measure large flat surfaces, e.g. floor or wall. It may find a surface behind the intended object. It is not a substitute for dense depth.
- Save reading stores a row in memory, then Share CSV sends the text to another app (not a file attachment). Share before closing; logs are not persistent in v0.1.
- Camera report lists the camera IDs, focal lengths, aperture, intrinsics, poses, distortion and concurrency metadata where exposed. Share that report to assess whether direct stereo could be added. A logical camera ID or a concurrency list alone does not prove simultaneous physical stream capture.

## Portability and implementation boundaries
- Runtime ARCore availability, installation and `Session.isDepthModeSupported(AUTOMATIC)` gate the depth engine. No hard-coded Realme focal length or baseline.
- ARCore performs visual/inertial estimation using its supported camera configuration; the app does not explicitly access two rear cameras or force camera selection.
- On ARCore devices without depth, plane-only measurements can be enabled. Without ARCore, this version is diagnostics-only. Android 7+ minimum SDK is not a guarantee of AR support.
- A future Camera2/OpenCV stereo engine would require simultaneous physical YUV capture, matching timestamps, verified camera intrinsics/extrinsics or calibration, rectification with common field of view, then disparity/triangulation. A future monocular mode would require scale from a reference, VIO or a validated metric-depth model. Neither engine is implemented here.
- Current prototype has no object detector, depth heatmap, iOS version, persistent history or production UI testing.

## Validation protocol
Use a tape measure from approximately the rear camera optical center to a flat matte target. Aim at the target center and keep the phone still after a brief initialization movement. Record at least 10 separate acquisitions (re-aim between trials) at 0.5, 1, 1.5, 2, 3 and 5 m. Repeat under different lighting and textures, and separately for each phone and measurement method. Use `validation_template.csv` to record actual and estimated values, failures and observations. Compute MAE, RMSE, signed bias, relative error and valid-measurement rate. Do not discard failed trials. For moving objects repeat a separate dynamic protocol. MAD is only a local temporal spread. No real-world accuracy is claimed before testing.

## Source references
- Google supported devices: https://developers.google.com/ar/devices/
- ARCore Depth: https://developers.google.com/ar/develop/java/depth/developer-guide
- HitResult: https://developers.google.com/ar/reference/java/com/google/ar/core/HitResult
- Android multi-camera: https://developer.android.com/media/camera/camera2/multi-camera

## Verification status
Source project generated and inspected; the standalone median/MAD helper was tested using Java. Android compilation, APK packaging, camera compatibility and on-device measurements have not been verified because the authoring environment does not contain the Android SDK/Gradle or your phone. Treat as an experimental prototype.
