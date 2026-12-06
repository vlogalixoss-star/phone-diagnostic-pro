# SpeedClean Pro

SpeedClean Pro is an Android storage inspection and maintenance app built with Kotlin and Jetpack Compose.

## Features

- Scans the app's own cache and user-authorized shared folders.
- Finds stale temporary files, exact duplicate files, and large/old files for manual review.
- Lists large videos and stale video-cache fragments.
- Requires the user to select files and confirm before deletion.
- Analyzes storage categories and the largest accessible files.
- Shows real system RAM and storage metrics.
- Clears only SpeedClean Pro's own cache directories; it does not kill other apps or claim to increase physical RAM.
- Includes local file inspection, APK/file heuristics, scan history, Arabic/French/English resources, and AdMob consent support.

## Important Android storage limits

Android does not let ordinary apps silently scan or clean every other app's private data or cache. Shared folders must be granted through Android's system folder picker. For broader inspection, add folders such as **Download**, **DCIM**, **Pictures**, **Movies**, and **Documents** from the cleaner screen. The app stores those folder permissions so later scans can reuse them.

Large or old personal files are suggestions only and are never preselected. Temporary files are listed only when their names use known incomplete-file suffixes and they are at least 24 hours old. Exact duplicate detection is bounded to keep scans responsive.

## Build with GitHub Actions

1. Push the project to the `main` branch of your GitHub repository.
2. Open **Actions** and select **Android Build**.
3. Wait for unit tests and the debug build to finish.
4. Download the `SpeedClean-Pro-APK` artifact from the successful run. GitHub downloads the artifact as a ZIP; extract it to get the APK.

The workflow builds a **debug APK for testing**. A Play Store release requires a separately configured upload keystore and a signed release AAB.

## Local build

Open the project folder in Android Studio and let Gradle sync. The project uses Gradle 9.3.1 and Java 17.

## Privacy

Scanning and file analysis are performed on-device. The app does not upload scanned file contents to a server. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and [DATA_SAFETY_GUIDE.md](DATA_SAFETY_GUIDE.md) for the app's privacy and data-safety documentation.
