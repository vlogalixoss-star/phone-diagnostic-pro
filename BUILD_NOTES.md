# Phone Diagnostic Pro build notes

- This repository now contains the standalone Phone Diagnostic Pro hardware-diagnostics app.
- Legacy SpeedClean cleaner, storage, scanner, database, preferences, and advertising modules have been removed from the app source set.
- Application ID: `com.marocapps.phonediagnosticpro`.
- AdMob is not included or initialized in this diagnostic-only build.
- CI uses Java 21 and Gradle 9.3.1; run `gradle testDebugUnitTest assembleDebug`.
- The release package must be signed with a key owned by the developer before Play Store publication.
