# 🧲 NetMagnet

<p align="center">
  <img src="app/src/main/res/drawable/netmagnet_icon.png" width="130" height="130" alt="NetMagnet Logo" style="border-radius: 26px;" />
</p>

<p align="center">
  <strong>The Sovereign WebApp & APK Generator for Android</strong><br>
  <em>Bridging the superpowers of Hermit with the on-device compilation of APKTool M.</em>
</p>

<p align="center">
  <a href="https://github.com/DemetryusGuajara/NetMagnet/actions"><img src="https://img.shields.io/badge/build-passing-brightgreen.svg" alt="Build Status" /></a>
  <a href="https://github.com/DemetryusGuajara/NetMagnet/releases"><img src="https://img.shields.io/badge/version-v1.0.0-blue.svg" alt="Version" /></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/platform-Android%2024%2B-green.svg" alt="Platform" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-purple.svg" alt="License" /></a>
</p>

---

## 🌐 Translations / Idiomas
- [🇧🇷 Português (Brasil)](README-pt.md)
- [🇪🇸 Español](README-es.md)

---

## 💡 What is NetMagnet?

**NetMagnet** was born out of frustration with existing "Lite App" browsers and Web wrappers. While tools like **Hermit** provide sandbox wrappers, they suffer from critical drawbacks:
1. **Broken Blob Downloads:** Modern web applications generating client-side files (`blob:`) often crash or fail to download.
2. **Missing Multi-File Selection:** When an upload picker asks for multiple files, conventional wrappers force you to pick one by one.
3. **Android Recent Apps Confusion:** All wrappers share the parent browser's icon and task name in the Android App Switcher, turning split-screen multitasking into a guessing game.
4. **Desktop Dependency:** Packaging a real `.apk` typically requires a desktop workstation with Android Studio or CLI toolchains.

**NetMagnet solves this by fusing the best of Hermit with the on-device packaging philosophy of APKTool M:**
- **Hermit Superpowers:** Adblocker, automatic cookie banner/notice removal, background media playback, custom Userscripts, global CSS injection, and Reader Mode.
- **APKTool M Superpowers:** Directly builds, packages, and signs standalone WebApp APKs right on your Android phone, without a computer.
- **Split-Screen Multitasking:** Each generated WebApp installs as its own independent Android app (unique package name), so it shows its real name and icon in the Recent Apps screen.

---

## ✨ Key Features

### 🧲 1. Precision Icon Cropper & Catalog
- **True 1:1 Aspect Ratio:** Crops without squishing or stretching portrait/landscape photos.
- **50% Dark Shading Overlay:** Crystal-clear visual delimiter of the exact visible icon region.
- **Clamped Pan & Zoom:** Guaranteed boundaries—the image never floats out of the frame at minimum zoom.
- **60+ Minimalist Filled Vector Icons:** Curated catalog paired with 12 soft pastel colors.
- **Automatic Favicon Fetcher:** Pulls 256px high-res icons directly from target web domains.

### 🚀 2. Distinct Recent Apps Identification (Split-Screen Ready)
- Each WebApp gets a unique package name (`com.netmagnet.webapp.gN`), so Android treats it as a separate app.
- In Android's Recent Apps (App Switcher) and Split-Screen chooser, your WebApps appear as independent applications with their actual brand icons.

### 📦 3. On-Device APK Generation
- Assembles standalone, signed APK packages right on your phone.
- One-tap install via Android Package Installer or share via the system sharesheet.
- (Home Screen pinning is out of scope — NetMagnet is an APK factory, not a PWA manager.)

### 🛡️ 4. Enhanced Web Engine
- **Full Blob Protocol Support:** Custom JavaScript bridge intercepts `blob:` downloads, converting them to native streams saved straight to your `Downloads` directory.
- **Multi-File Chooser:** Full `FileChooserParams.MODE_OPEN_MULTIPLE` integration for selecting multiple photos, PDFs, or files at once.
- **Cookie Notice / Consent Suppression:** Automatically intercepts and hides invasive CMP popups, banners, and alert dialogs.
- **Content Adblocker:** Proactively blocks known ad and tracking networks.
- **Background Media Playback:** when audio/video is playing, the WebView is not paused on app switch, so playback continues while you browse other apps.
- **Force Dark Mode:** Injects dark CSS with `#121212` backgrounds and high-contrast typography.
- **Reader Mode:** Distills clutter into clean, serif article typography with scalable text sizes.

### 👥 5. Multi-Account Isolation & Bookmarks
- Bottom drawer row with side-by-side Account switcher and Quick `+` button.
- Custom names, icons, and pastel colors per account profile.
- Completely isolated bookmarks per account—no overlapping clutter.
- Bookmarks display full titles without truncation (`...`).

### 💾 6. Four-Part Backup & Restore
Dedicated JSON backup tabs for:
1. **Userscripts** (`.json`)
2. **Custom CSS** (`.json`)
3. **Site Configuration** (Accounts and Bookmarks)
4. **App Preferences** (Privacy and Theme toggles)

---

## 🛠️ Building & Contributing

### Requirements
- Android SDK 24+ (Android 7.0 to Android 15+)
- JDK 17
- Gradle 8.x

### Build Command
```bash
./gradlew assembleDebug
```
The output APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Continuous Integration (CI)
Every commit to `main` triggers our automated [GitHub Actions Workflow](.github/workflows/build.yml) which compiles and releases the debug APK.

---

## ❤️ Support & Credits

- **Repository:** [https://github.com/DemetryusGuajara/NetMagnet](https://github.com/DemetryusGuajara/NetMagnet)
- **Author Profile:** [DemetryusGuajara](https://github.com/DemetryusGuajara)
- **Developed with love ❤️ by [MediaMind Labs](https://github.com/DemetryusGuajara)**

> *Consider supporting the development of this project by starring the repository on GitHub or sharing it with the Android power-user community!*
