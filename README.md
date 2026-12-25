# PourLedger

Version 0.5: fills in bean details from bag photos (on the device, or with Gemini if you add a key in Setup), plus home screen, brew logging, bean library, and backup and sync through a file you choose (for example in Google Drive).

Set up backup on the Home screen. Without it, uninstalling the app deletes your data.

## Build with Android Studio
1. Unzip, then File > Open and choose the PourLedger folder.
2. Wait for the Gradle sync to finish.
3. Plug in your phone (USB debugging on) and press Run.

## Or build on GitHub
1. Create a **private** repository and upload the contents of this folder, including the hidden `.github` folder.
2. Open the Actions tab and wait for "Build APK" to finish.
3. Download PourLedger-apk, unzip it on your phone and install the APK.

`app/debug.keystore` signs your test builds so updates keep your data. Keep the repository private.
