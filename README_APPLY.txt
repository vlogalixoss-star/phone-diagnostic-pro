PHONE DIAGNOSTIC PRO - CLEANED PROJECT

This ZIP is based on repository main commit 6d2f080157afa34ba1b5529baca9d02a60146701.
It removes unused SpeedClean cleaner/scanner/database/ads modules, removes obsolete translations/resources,
removes the old custom Application class from AndroidManifest, hardens optional Android service access,
and adds a Robolectric MainActivity launch smoke test.

Apply to an existing Termux clone:
1) Extract this ZIP to a separate folder.
2) Copy its project contents over the existing PhoneDiagnosticRepo clone.
3) Run: bash APPLY_CLEANUP.sh from inside PhoneDiagnosticRepo.
4) Review git status, then commit and push.

The APK build must still pass GitHub Actions. This environment did not have Gradle/Android SDK installed,
so no full Android build or runtime test is claimed here.
