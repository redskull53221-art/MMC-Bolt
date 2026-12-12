# MMC BOLT AI — Export & Signed Release APK Guide

Build and sign a standalone release `.apk` for free direct distribution on Android devices (no Google Play Store account or developer fee required).

---

## 1. Project Identity & Requirements

- **App Name**: `MMC BOLT AI`
- **Application ID**: `com.aistudio.mmcbolt.kxwptv`
- **Min SDK / Target SDK**: API 24 (`Android 7.0`) / API 36
- **IDE**: Android Studio Meerkat / Narwhal or newer (supporting AGP `9.1.1` & JDK 17+)
- **Included Features**: Multi-assistant AI chat (`MMC BOLT`, `FRIDAY`, `CODDER`, `BIGAPPLE`), offline Room chat history & keyword search, folder categorization, DataStore `SettingsScreen` (Dark/Light Mode, retention, cache controls), Firestore feedback & sync, PDF/TXT export, voice input, and custom MMC BOLT adaptive branding.

---

## 2. Export & Open in Android Studio

1. In Google AI Studio, export the project using **Download as ZIP** (or **Push to GitHub** and run `git clone`).
2. Extract the ZIP archive into a clean local directory (avoid spaces or special characters in the folder path).
3. Open **Android Studio** → **File → Open** → select the extracted root project folder → wait for **Gradle Sync** to finish.
4. Confirm an empty `.env` file exists beside `.env.example` if requested by the Secrets Gradle Plugin. Android Studio automatically generates your machine's `local.properties` (`sdk.dir=...`).

---

## 3. Generate a Release Keystore (`.jks`)

Create one private release keystore and reuse it for all future updates of **MMC BOLT AI** (Android refuses upgrades if the signing certificate changes).

### Option A — Android Studio Keystore Wizard (Easiest)

1. Click **Build → Generate Signed App Bundle / APK...**
2. Select **APK** → click **Next**.
3. Under **Key store path**, click **Create new...**.
4. Save the `.jks` file **outside** your Git repository (e.g., `~/keystores/mmc-bolt-release.jks`).
5. Enter a strong **Password**, set **Alias** to `upload` (matching `app/build.gradle.kts`), enter a **Key Password**, set **Validity (years)** to `25`, and fill in at least **First and Last Name** (`MMC BOLT AI`).
6. Click **OK**.

### Option B — Terminal (`keytool`)

```bash
mkdir -p ~/keystores
keytool -genkeypair -v \
  -keystore ~/keystores/mmc-bolt-release.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 9125
```

> **Security**: Back up `mmc-bolt-release.jks` and both passwords in a password manager. `.gitignore` already excludes `*.jks`, `*.keystore`, `keystore.properties`, and `.env`.

---

## 4. Register Release SHA-1 & SHA-256 Fingerprints in Firebase

Release APKs signed with your new `.jks` file have different certificate hashes than debug builds. Register them so **Google Sign-In**, **Firestore**, and **Firebase AI Logic (App Check)** work in release APKs:

1. Print your release fingerprints:
   ```bash
   keytool -list -v -keystore ~/keystores/mmc-bolt-release.jks -alias upload
   ```
2. Open **Firebase Console** → project `gen-lang-client-0349542177` → **Project Settings → Your apps → `com.aistudio.mmcbolt.kxwptv`**.
3. Click **Add fingerprint**, add both **SHA-1** and **SHA-256**, and save.
4. Download the updated `google-services.json` if prompted and replace `app/google-services.json`.

---

## 5. Signing Build Types in `app/build.gradle.kts`

`app/build.gradle.kts` already defines `signingConfigs.create("release")` and binds it to `buildTypes.release`:

```kotlin
signingConfigs {
  create("release") {
    val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
    storeFile = file(keystorePath)
    storePassword = System.getenv("STORE_PASSWORD")
    keyAlias = "upload"
    keyPassword = System.getenv("KEY_PASSWORD")
  }
}

buildTypes {
  release {
    isCrunchPngs = false
    isMinifyEnabled = false
    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    signingConfig = signingConfigs.getByName("release")
  }
}
```

### Choose How You Supply Credentials Locally

- **Android Studio Signing Wizard (Zero Edits)**: Leave `app/build.gradle.kts` unchanged and enter your keystore path, alias (`upload`), and passwords inside **Build → Generate Signed App Bundle / APK...** (Step 6).
- **Command-Line Build via Environment Variables**:
  ```bash
  export KEYSTORE_PATH="$HOME/keystores/mmc-bolt-release.jks"
  export STORE_PASSWORD="your-store-password"
  export KEY_PASSWORD="your-key-password"
  ./gradlew assembleRelease
  ```
- **Optional Local `keystore.properties` (After Export Only)**: If you prefer persistent local CLI builds without exporting shell variables, create an untracked `keystore.properties` file in the root folder (`storeFile=...`, `storePassword=...`, `keyAlias=upload`, `keyPassword=...`) and load it with `java.util.Properties` inside your local exported `app/build.gradle.kts`.
- **R8 Minification Note**: `app/proguard-rules.pro` already includes `-keep` rules for `com.example.domain.model.**` should you later enable `isMinifyEnabled = true`.

---

## 6. Build & Verify the Signed Release APK in Android Studio

1. Open **Build → Generate Signed App Bundle / APK...** in Android Studio.
2. Select **APK** (not Android App Bundle) and click **Next**.
3. Select `~/keystores/mmc-bolt-release.jks`, enter **Key store password**, set **Key alias** to `upload`, enter **Key password**, and click **Next**.
4. Select the **`release`** build variant and click **Create** (or **Finish**).
5. When Gradle finishes `:app:packageRelease`, click **locate** in the notification banner to open `app-release.apk` (also output under `app/build/outputs/apk/release/app-release.apk` for CLI builds).

### Verify Signature & Sideload

```bash
apksigner verify --print-certs app/release/app-release.apk
```

Transfer `app-release.apk` to any Android device via USB, cloud drive, or messaging, allow **Install unknown apps** when prompted, and launch **MMC BOLT AI** directly with no Play Store account required.
