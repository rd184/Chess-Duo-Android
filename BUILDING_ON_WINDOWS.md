# Build Chess Duo on your Windows laptop

This project targets Android SDK 35 and uses Android Gradle Plugin 8.7.3 (Gradle 8.9 compatible) and JDK 17+.

## A. Open the project

1. Extract `ChessDuo-Android-Project.zip`.
2. In Android Studio choose **File → Open** and select the extracted `ChessDuo` directory.
3. If Android Studio asks which Gradle installation to use, select your local Gradle 8.9 installation if it is still at `C:\Gradle\gradle-8.9`.
4. For Gradle JDK, select Android Studio's bundled JBR (your earlier setup used `C:\Program Files\Android\Android Studio\jbr`).
5. Open **Tools → SDK Manager**. Under **SDK Platforms**, install Android 15 / API 35. Under **SDK Tools**, install Android SDK Build-Tools and Platform-Tools.
6. Press **Sync Project with Gradle Files**. The first sync needs internet to download dependencies, including Chesslib from JitPack.

## B. Build a debug APK

1. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
2. Wait for `BUILD SUCCESSFUL`.
3. In the notification, click **locate**.
4. Expected file: `ChessDuo\app\build\outputs\apk\debug\app-debug.apk`.

If the menu is unavailable, use Android Studio's Terminal in the project root:

```powershell
gradle :app:assembleDebug
```

If your Gradle executable is not on PATH, use:

```powershell
& 'C:\Gradle\gradle-8.9\bin\gradle.bat' :app:assembleDebug
```

## C. Install on Android phone

**USB method:** Enable Developer options and USB debugging on the phone, connect it by USB, accept the debugging prompt, select the phone in Android Studio, and press **Run**.

**APK transfer method:** Copy `app-debug.apk` to the phone. Open it from Files/Downloads. If Android blocks it, open Settings → Security/Privacy → Install unknown apps and allow the file manager you used. Install the APK, then turn that permission off again if you prefer.

A debug APK is suitable for personal testing. Before sharing a public release, use **Build → Generate Signed Bundle / APK → APK**, create and safely back up a signing key, choose the `release` variant, and finish the wizard. Never lose the signing key if you plan to publish updates under the same app identity.
