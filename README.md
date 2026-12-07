# Phone Diagnostic Pro

Android hardware diagnostics app built with Kotlin and Jetpack Compose.

## Current diagnostic modules
- Hardware test hub with manual test entry points.
- Battery level, charging state, and temperature reported by Android.
- Display color-pattern and touch-tap check.
- Sensor inventory reported by Android.
- Device, Android, RAM, Java heap, and app-process CPU-time information.
- Flashlight toggle when a flash unit is exposed by the device.
- Launches the installed camera app for manual camera inspection.

## Important limitations
- Battery health/capacity is not inferred from charge percentage; OEM support varies.
- Sensor listing confirms availability, not sensor accuracy or live response.
- The CPU time shown is for this app process, not global CPU utilization.
- Camera lens quality, focus, and front-camera selection require manual inspection.
- Some hardware features are absent on some devices.

## Build
Use Java 21 and Gradle 9.3.1:
```bash
gradle testDebugUnitTest assembleDebug
```

Application ID: `com.marocapps.phonediagnosticpro`
