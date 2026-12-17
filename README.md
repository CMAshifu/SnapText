# SnapText

By **Miracle Computer Technologies** — [MiracleComputer.us](https://MiracleComputer.us)

A simple Android app: take a photo (or pick one from your gallery), and it reads the words in it so you can copy and paste them.

- Text recognition runs **on your phone** (Google ML Kit). It works offline, and your photos are never uploaded.
- You can edit the result, long-press to select part of it, tap **Copy**, **Save** it for later, or **Share** it to another app.
- In your Gallery you can also tap **Share → SnapText** on any photo.
- Works best on printed text in Latin-alphabet languages (English, Spanish, French, etc.).

## In the app

**Gestures and shortcuts:**

- **Saved texts:** swipe a text right to copy it, or left to delete it (tap **Undo** if you change your mind).
- **Main screen:** swipe left to open Saved texts. Double-tap the text box to copy all the text.
- **App icon:** long-press the SnapText icon for **Take photo**, **From gallery** and **Saved texts**. Drag one onto your home screen to make its own icon.
- **Quick Settings tile:** swipe down from the top of the screen, tap the pencil (Edit), and drag the **SnapText** tile into your tiles. One tap then opens the camera from any app.

**Auto-copy codes (SnapText+ Personal version only):** tap the gear, then **Auto-copy codes**. When a text message arrives with a 6-digit code and words like "code", "verification", "OTP" or "PIN", SnapText copies the code and shows "Code 482913 copied". The code is hidden in the clipboard preview and on the lock screen, and the clipboard clears after 1 minute. Nothing is saved or sent anywhere.

Because SnapText isn't installed from the Play Store, Android may block the text message permission at first. If so, SnapText shows the steps: **Settings → Apps → SnapText → ⋮ → Allow restricted settings**, then **Permissions → SMS → Allow**.

**Saving text for later:** after reading a picture, tap **Save**. Tap the **bookmark** at the top to open **Saved texts**, where you can Copy, Share, Edit or Delete each one (tap a card to copy it quickly), then paste it into any other app. Saved texts stay on your phone only.

Tap the **gear** at the top right:

- **Theme** lets you choose Light, Dark, or System default (follows your phone's setting). Your choice is remembered.
- **Help** explains how to use the app.
- **About** shows the version number, your business name and a link to MiracleComputer.us.

The version number also shows in small print at the bottom of the screen.

To change the version number, edit `versionName` (what people see, such as "1.1") and `versionCode` (raise by 1 each release) in `app/build.gradle.kts`.

## Two versions

- **SnapText** (`SnapText.apk`): for customers. No text-message features, so it installs without security warnings.
- **SnapText+** (`SnapText-Personal.apk`): the personal version, which adds Auto-copy codes. It can be installed alongside SnapText.

Both are signed with the key stored in GitHub Secrets (`SIGNING_KEYSTORE` and `SIGNING_PASSWORD`). Keep a backup of that key: without it, future versions can't update the app already on people's phones.

## Build it with GitHub (no computer needed)

1. Put these files in a GitHub repository, keeping the folder structure exactly as it is.
2. Each push starts a build automatically. Open the repo's **Actions** tab and wait for the green check (about 3–5 minutes).
3. Tap the finished run, scroll to **Artifacts**, and download **SnapText-for-customers** or **SnapText-Personal** (a .zip).
4. On your phone, open the zip and tap `SnapText.apk` or `SnapText-Personal.apk`. When Android asks, allow installs from that app (your browser or Files app), then tap **Install**.

If you want a fresh build later, go to **Actions → Build APK → Run workflow**.

## Files

```
.github/workflows/build.yml     GitHub build instructions
app/build.gradle.kts            App settings and libraries
app/src/main/AndroidManifest.xml
app/src/main/java/com/snaptext/app/MainActivity.kt   All the app logic
app/src/main/res/               Screen layout, text, theme, app icon
```
