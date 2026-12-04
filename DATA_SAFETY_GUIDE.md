# Google Play Data Safety & Policy Compliance Guide

Use this checklist when filling out the **Data Safety** and **App Content** sections in Google Play Console for **SpeedClean Pro**:

## 1. Permissions Declaration
- `INTERNET` & `ACCESS_NETWORK_STATE`: Normal install-time permissions used solely by Google Mobile Ads SDK when AdMob IDs are configured.
- **No broad storage permissions** (`MANAGE_EXTERNAL_STORAGE`, `READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`) are declared.
- **No `QUERY_ALL_PACKAGES` or `BIND_ACCESSIBILITY_SERVICE`** is requested.

## 2. Data Safety Form Answers
- **Does your app collect or share any of the required user data types?**
  - **If AdMob is enabled (`ADMOB_APP_ID` configured):** Select **Yes** and declare the data collected automatically by the Google Mobile Ads SDK:
    - *Device or other IDs* (Advertising ID): Collected & Shared, Purpose = Advertising or marketing.
    - *App activity* (Ad interactions) & *Diagnostics* (SDK crash/performance): Collected & Shared, Purpose = Advertising or marketing, Analytics.
  - **User files, photos, videos, documents, installed apps:** **Not collected** and **Not shared** (all scanning occurs locally on-device via SAF).
- **Is all user data collected encrypted in transit?** Yes (Google Mobile Ads uses HTTPS/TLS).
- **Do you provide a way for users to request data deletion?** Declare that local scan history can be cleared inside App Settings and ad personalization/consent can be withdrawn via UMP Privacy Options.

## 3. Store Listing Claims Compliance
- Describe Performance Advisor accurately as monitoring RAM/storage and clearing app-internal caches + linking to Android System Settings (never claim "2x speed" or "kills all background apps").
- Describe Security Inspector accurately as local heuristic & APK manifest inspection (never claim full real-time cloud antivirus protection).
- Set your real AdMob IDs (`ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID`) via AI Studio Secrets or `.env` before building the Release AAB.
