# Cover Saver for Boox

Makes your Boox e-reader's sleep screen show the cover of the book you're currently reading in the built-in reader (NeoReader). Open a different book and the screensaver follows.

- No root, no PC needed after install
- Tiny (~13 KB), no internet access, no data collected
- Works with any format the Boox reader shows a cover for (EPUB, PDF, MOBI, ...)

> Not affiliated with Onyx / Boox. Tested on a **Boox Page, firmware 4.2 (Android 11)**. Other Boox models on firmware 4.x should work the same way, but they aren't tested. If it works (or doesn't) on your device, please [open an issue](../../issues) and say which model.

---

## Install guide

Menu names below are from Boox firmware 4.2 in English. They may be worded slightly differently on your device.

### 1. Download and install the app

**Option A: directly on the Boox (easiest)**

1. On the Boox, open the browser and go to this repository's **Releases** page:
   `https://github.com/OmerDavidson/boox-cover-screensaver/releases/latest`
2. Tap **`coversaver.apk`** to download it.
3. Open the download (from the browser's download notification, or **Storage → Download**) and tap **Install**.
   - If Android says installing from this source isn't allowed, tap **Settings**, turn on **Allow from this source**, go back and tap **Install** again.

**Option B: from a computer over USB**

1. Download `coversaver.apk` from the [latest release](../../releases/latest) on your computer.
2. Connect the Boox with a USB cable and copy the APK into its **Download** folder.
3. On the Boox open **Storage → Download**, tap `coversaver.apk`, then **Install** (allow installing from this source if asked).

**Option C: with adb** (if you already have USB debugging set up)

```sh
adb install coversaver.apk
```

### 2. Stop Boox from freezing the app (important!)

Boox automatically "freezes" (disables) newly installed apps. A frozen Cover Saver silently does nothing.

1. Go to the **Apps** tab.
2. Tap the **snowflake ❄ icon** at the top of the screen.
3. Find **Cover Saver** in the list and make sure its switch is **OFF**.
   *(In this list, ON means "freeze this app". You want it OFF.)*

Optional: on the same screen you can turn off **"Auto-freeze apps after installing"** so this doesn't happen to future apps.

Then let it keep running in the background:

1. Still in the **Apps** tab, **long-press** the Cover Saver icon → **Optimize**.
2. Open the **Others** tab.
3. Tap **Stay Active in the Background** (default: 5 minutes) → choose **Unlimited** → **OK**.

### 3. Start Cover Saver

1. In the **Apps** tab, tap **Cover Saver**.
2. If asked for access to files/storage, tap **Allow**.
3. You'll see a short message: **"Cover Saver is running"**. Nothing else opens, which is expected. From now on it runs in the background and starts automatically after a reboot.

### 4. Open the book you're reading

Open your current book in the built-in reader (any page), then go back to the home screen.
This creates the file `Screensaver/current_book.jpg` in the Boox's internal storage.

### 5. Point the Boox screensaver at that file (one time only)

1. Go to the **Apps** tab and open the **Screensaver** app.
2. On the **Screensaver settings** tab, tap **Choose image** (or **Select picture**).
3. On the **Local** tab you should see **current_book** showing your book's cover.
   If it isn't there, tap the **refresh ⟳ icon** at the top.
4. **Tick `current_book`** and **untick every other image** (e.g. `standby-1`). Otherwise the Boox will rotate between them.
5. Go back and tap **Done** under the preview.

> Don't use the **Apply** button that shows up when you tap an image's preview. That sets your *home screen wallpaper*, not the screensaver.

### 6. Test it

Press the power button. The sleep screen should show your book's cover. Open a different book, put it to sleep again, and the cover should change.

### Optional: power-off image

The screen shown when the Boox is **turned off** (not just asleep) can't be updated automatically. When you pick an image for it, Boox saves a private copy that other apps can't change.

You can still use the current cover there, but you have to refresh it yourself:

1. **Apps → Screensaver →** **Power-off image settings** tab.
2. Choose **current_book** and confirm.

When you start a new book, repeat this and **tap `current_book` again, even if it's already selected**. Boox only re-copies the image when you tap it. The preview will already show the new cover.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| Sleep screen still shows the old/default image | Make sure Cover Saver isn't frozen (step 2), then tap Cover Saver in Apps again. Make sure **only** `current_book` is ticked in the Screensaver app (step 5). |
| `current_book` isn't in the Screensaver app's list | Do step 4 (open a book), then tap refresh ⟳ in the Screensaver app. |
| Shows the previous book's cover | A book needs to be opened once in the built-in reader before its cover can be used. Open the book, then sleep the device. |
| Sleep right after opening a new book shows the previous cover | Cover Saver checks every 15 seconds while the screen is on. Wait a few seconds after opening a book before sleeping. |
| Stopped working after a reboot or firmware update | Repeat steps 2 and 3. A firmware update may have changed how Boox stores things. Please open an issue. |

### Uninstall

Long-press **Cover Saver** in Apps → **Uninstall**. Then in the Screensaver app, tick a different image so the sleep screen doesn't stay on the last cover.

---

## How it works

- The Boox reader keeps a database of your books (`content://com.onyx.content.database.ContentProvider/Metadata`) and caches a full-size cover for each one (`Thumbnail` table, `thumbnailKind = 'Original'`).
- The Boox screensaver re-reads its selected image file every time the device sleeps.
- Cover Saver copies the cover of the most recently opened book over `/sdcard/Screensaver/current_book.jpg`. It checks when the reader's database changes, every 15 seconds while the screen is on, and at screen-off. It does nothing while the device is asleep.
- It starts at boot. Boox background-restricts sideloaded apps on every boot, which blocks normal background services, so the work runs in the process Android starts for the boot event.

All the code is in [`src/dev/coversaver/CoverService.java`](src/dev/coversaver/CoverService.java).

## Building from source

Requires Android Studio (for its bundled JDK) plus the Android SDK **build-tools 36.0.0** and **platform 34**. No Gradle.

```sh
./build.sh          # produces coversaver.apk
```

`build.sh` uses Windows/Git Bash paths. Adjust `SDK` and `JAVA_HOME` at the top for macOS/Linux.

## License

[MIT](LICENSE)
