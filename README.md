# EQ-15 DSP Limiter (Android Kotlin)

Android **15-Band Graphic Equalizer DSP + Stereo Peak Limiter** app written in **Kotlin** (`minSdk 28` / Android 9+, `targetSdk 34` / Android 14).

## Dual DSP Architecture
1. **`DynamicsProcessingEngine.kt`** — Native Android `android.media.audiofx.DynamicsProcessing` (API 28+):
   - **15-Band Pre-EQ** (ISO 2/3-octave: `25, 40, 63, 100, 160, 250, 400, 630, 1k, 1.6k, 2.5k, 4k, 6.3k, 10k, 16k Hz`) with geometric-mean cutoff frequencies.
   - **Pre-Amp / Input Gain** (`-15 dB` to `+15 dB`).
   - **Stereo-Linked Peak Limiter** (`linkGroup = 0`) with Threshold, Ratio, Attack, Release, and Post-Gain (Makeup Gain).
   - Hosted inside `EqualizerService` (foreground service listening for `ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION` / `ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION` with global Session 0 fallback).

2. **`BiquadDspEngine.kt` + `TestAudioGenerator.kt`** — Pure Kotlin software DSP (*Double precision*):
   - 15 RBJ peaking biquad filters (*Transposed Direct Form II*) with bandwidth compensation.
   - Stereo-linked envelope-follower limiter + `tanh` soft-clip safety ceiling.
   - Wired directly to **Test Audio** so the 15-band EQ and **OUT PEAK / LIMIT GR** meters can be verified without external apps.

## Before Publishing to Google Play
- Change `applicationId` in `app/build.gradle.kts` from `"com.dsp.eq15"` to your own unique reverse-domain ID (e.g., `"com.yourname.eq15"`).
- Increment `versionCode` and `versionName` for every subsequent release.
- Check Google Play's current `targetSdk` requirement and bump `compileSdk` / `targetSdk` if required.
- Enable **Play App Signing** in Google Play Console and keep an offline backup of your upload keystore.

## Build a Signed Release App Bundle (`.aab`)

### Step 1: Generate Your Upload Keystore (Run Locally)
Never commit your keystore or passwords to Git (already excluded in `.gitignore`).

- **Linux / macOS:**
  ```bash
  chmod +x scripts/generate-keystore.sh
  ./scripts/generate-keystore.sh upload-keystore.jks upload
  ```
- **Windows:**
  ```bat
  scripts\generate-keystore.bat upload-keystore.jks upload
  ```
- **Or direct `keytool` command (JDK 17):**
  ```bash
  keytool -genkeypair -v -keystore upload-keystore.jks -storetype PKCS12 -keyalg RSA -keysize 2048 -validity 10000 -alias upload
  ```

### Option A: Android Studio (Recommended)
1. Extract this ZIP and open the `Equalizer15DSP` folder in Android Studio.
2. Wait for Gradle Sync to finish (JDK 17).
3. Go to **Build → Generate Signed App Bundle / APK...**.
4. Select **Android App Bundle**, then click **Next**.
5. Choose your `upload-keystore.jks` (or click **Create new...**), enter your keystore password, alias, and key password, then click **Next**.
6. Select the **release** build variant and click **Create**.
7. Output location: `app/build/outputs/bundle/release/app-release.aab`.

### Option B: Command Line (Gradle 8.7 + Android SDK)
1. Copy `keystore.properties.example` to `keystore.properties` and fill in your credentials.
2. Run:
   ```bash
   gradle bundleRelease --no-daemon
   ```
3. Verify the signature:
   ```bash
   jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
   ```
4. Output: `app/build/outputs/bundle/release/app-release.aab`.

### Option C: GitHub Actions (Cloud Build — No Android Studio Needed)
1. Push the contents of `Equalizer15DSP` (including `.github/`) to a **private** GitHub repository.
2. Encode your local keystore to Base64:
   - Linux: `base64 -w 0 upload-keystore.jks`
   - macOS: `base64 -i upload-keystore.jks | tr -d '\n'`
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))`
3. In your repo go to **Settings → Secrets and variables → Actions** and add:
   - `KEYSTORE_BASE64` — Base64-encoded keystore content
   - `KEYSTORE_PASSWORD` — Keystore password
   - `KEY_ALIAS` — Key alias (e.g., `upload`)
   - `KEY_PASSWORD` — Key password
4. Go to **Actions → Build Signed Release AAB → Run workflow** (or push a tag like `v1.0.0`).
5. Download the **`Equalizer15DSP-signed-release-aab`** artifact containing `app-release.aab`.

## Debug APK Build
- Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)** (`app/build/outputs/apk/debug/app-debug.apk`).
- GitHub Actions: run the **Build Android APK** workflow (`.github/workflows/build-apk.yml`).
