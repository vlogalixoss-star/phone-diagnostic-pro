# Google Play Data Safety — Phone Diagnostic Pro

Review the actual behavior of the final release before submitting the Play Console form.

## Current diagnostic behavior
- The app reads battery status and temperature exposed by Android.
- The app lists sensors exposed by Android.
- The app displays device model, Android version, memory values, and this app process CPU time.
- The app can request Camera permission to control the flashlight. The camera test launches the installed camera app.
- Diagnostic values are displayed locally. The current diagnostic screens do not upload readings or create user accounts.

## Important
Do not claim that the app measures laboratory battery health, certifies camera quality, or reports global CPU usage. Re-check the manifest and SDK behavior if advertising, analytics, crash reporting, or any network service is added later.
