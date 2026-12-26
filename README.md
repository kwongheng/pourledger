# PourLedger

An Android app for recording pourover coffee: your beans, your recipes and how each cup tasted.

This is a small personal project, shared as is.

## Features

- **Bean library:** roaster, origin, region, farm, varietal, process, tasting notes and photos, with a separate entry for each bag and its roast date
- **Fill in from bag photos:** read on the phone, or by an AI service using your own API key
- **Brew log:** grinder, dripper, paper, dose, water, temperature, time, TDS, taste scores, notes and rating
- **Pour structures:** any number of pours, including switch (hybrid) drippers
- **Extraction yield:** `EY % = TDS % x beverage out (g) / dose (g)`
- **Reuse recipes:** brew an earlier recipe again, or copy the last one
- **Backup and sync:** through one file that you choose, for example in Google Drive

## Requirements

- Android 9 or later
- To build: Android Studio Ladybug (2024.2.1) or newer, with Android SDK 35

## Build and install

### With Android Studio

1. Clone this repository and open the folder in Android Studio.
2. Wait for the Gradle sync to finish. If asked, install Android SDK 35.
3. Connect a phone with USB debugging turned on, or start an emulator.
4. Press **Run**.

On Samsung phones, Auto Blocker may need to be turned off while you turn on USB debugging and install.

### With GitHub Actions

Fork the repository, open the **Actions** tab and run **Build APK**. Download the `PourLedger-apk` file from the finished run, unzip it and install the APK.

Each GitHub build is signed with a new temporary key, so it cannot install over an earlier one. Sync your data before uninstalling, or build with Android Studio, which keeps the same key on your computer.

## Using the app

1. In **Gear**, add your grinder, dripper, paper types and pour structures.
2. In **Beans**, add a bean, then add a bag. A brew is always logged against a bag.
3. In **Brews**, log your brew. TDS is entered by hand and the yield is calculated.

## Backup and sync

1. On **Home** or **Setup**, create a backup file and pick a location such as Google Drive.
2. On another device, choose **Use an existing backup file** and select the same file.
3. Tap **Sync now**. Sync is not automatic.

If the same record was edited on two devices, the newer edit is kept. The backup file is **not encrypted** and contains your records and photos, so think before sharing it.

## AI photo reading (optional)

In **Setup**, add a key for Google Gemini, Anthropic Claude, OpenAI or an OpenAI-compatible service, then choose which one to use.

- Your photos are sent to the service you choose, under its terms and prices.
- Keys are stored in the app's private storage and are left out of sync and Android backup.
- Never commit an API key to this repository.

Without a key, photos are read on the phone with Google's ML Kit, which is less accurate. Always check what was filled in.

## Your data

Records and photos are stored on your device. Uninstalling the app deletes them unless you have synced them.

## Built with

Kotlin, Jetpack Compose, Room (SQLite), ML Kit text recognition and Coil.
