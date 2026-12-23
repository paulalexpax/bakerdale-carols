# Bakerdale Carol

Malayalam Christmas carol book of St. Andrew's CSI Church, Bakerdale, Chalamattom.

Open it: https://paulalexpax.github.io/bakerdale-carols/

## What is here

| File | What it is |
|---|---|
| `songs.txt` | The song list. The website and the Android app check it when they are online. |
| `index.html` | The whole app: screens, styles, code, fonts and a built-in copy of the songs. |
| `sw.js`, `manifest.webmanifest`, icons | Let the website work offline and sit on the Home Screen. |
| `tools/release.py` | Sorts the songs A to Z by sound, renumbers them and refreshes the built-in copy. |
| `android/` | The Android app, which shows `index.html` from the phone and updates it from the website. |
| `bakerdale-carol.apk` | The ready Android app. `bakerdale-carol-<version>.apk` is the same file, for the update notice. |

## Change a song or the app

1. Edit `songs.txt` or `index.html`.
2. Run `python3 tools/release.py`. Needs Python 3 and OpenSSL. **Never skip this after editing `index.html`**, or the browser will refuse to run the page.
3. Commit and push to `main`. The website updates in a few minutes, and the apps follow when they are next online.

In `songs.txt`, `@@ number|letter|id|title` starts a song. For a new song write `@@ 0|G|0|Title`, where the letter is its English sound. `> ` indents a line, `>> ` puts a cue on the right, a Tab splits off a repeat such as `(2)`, and `%% ` is a small credit line. Never change an id. The `<` sign is not allowed.

To try the app on a computer, run `python3 -m http.server` here and open http://localhost:8000.

## Two versions

- **Content version**, such as `2026.12.24.v2.0` (the date, then the release that day): the screens and songs. `release.py` renews it from the date every time, and it reaches everyone by itself.
- **App version**, such as `2.0`: the installed Android file, set by `versionName` in `android/AndroidManifest.xml`. It changes only when something in `android/` changes, and people must install the new file.

About shows both.

## Security

- The Android app accepts a new page only if it is signed with `update-key.pem`. `release.py` signs it when the file is in `android/key/`. Without it the website still updates, and song changes still reach the app, but changes to the page do not.
- The page runs only its own scripts. It can contact only its own song list and the GoatCounter address below.
- The app counts days opened, songs and features used, app version and phone model through GoatCounter. It sends no name, phone id or typed text, and anyone can switch it off in About. The site code is `COUNTER` in `index.html`; empty switches it off for everyone.
- `release.py` refuses a damaged or suspicious song list, and the app refuses one too, including any over 2 MB.
- Do not give the site a custom domain without a new Android app first: installed apps do not follow the redirect.
- `android/key/` is ignored by git. Never add either key to this repository.

## Build the Android app

This is needed only when something in `android/` changes. On Ubuntu:

    sudo apt install default-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
    bash android/build.sh

Raise `versionCode` and `versionName` in `android/AndroidManifest.xml` first. When the new app is ready, save it as both `bakerdale-carol.apk` and `bakerdale-carol-<version>.apk`, set `LATEST_APP` in `index.html` to that version, and add its changes to the notice and to What's new. Older apps then show "Update available". Put the signing key files (`carol.keystore` and `password.txt`) in `android/key/`. Without them the script makes a new key, and phones will refuse that app as an update to the one already installed. 
