# SpeedClean Pro build notes

- The uploaded source archive did not contain `gradlew`, `gradlew.bat`, or `gradle-wrapper.jar`.
- The Codemagic workflow now creates the official Gradle 9.3.1 wrapper using the Gradle installation available on the Codemagic build machine, then runs tests and the signed AAB build through `./gradlew`.
- Release signing uses the existing Codemagic Android signing identity `wifi_hunter_release` and alias `wifi_hunter_release`.
- The existing Android application ID is intentionally preserved: `com.aistudio.safiaclean.krmqvx`.
- AdMob identifiers are configured in `.env.example` and in the manifest placeholder fallback. They are public AdMob identifiers, not account passwords.
- A successful build has not yet been verified in this offline editing environment. Codemagic must complete the build and tests before the AAB is considered ready.
