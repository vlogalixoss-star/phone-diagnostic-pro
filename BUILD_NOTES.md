# Phone Diagnostic Pro build notes

- Product identity changed from SpeedClean Pro to Phone Diagnostic Pro.
- Application ID: `com.marocapps.phonediagnosticpro`.
- The old AdMob app ID and old WiFi Hunter signing alias were removed from the release configuration.
- Configure a new release signing key for this package before publishing to Google Play.
- The repository ZIP does not include `gradle-wrapper.jar`; CI generates the wrapper before the Codemagic build.
- Build/test validation must be completed in GitHub Actions or Codemagic. No local Gradle executable is assumed.
