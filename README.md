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
| `bakerdale-carol.apk` | The ready Android app. |

## Change a song or the app

1. Edit `songs.txt` or `index.html`.
2. Run `python3 tools/release.py`. Needs only Python 3.
3. Commit and push to `main`. The website updates in a few minutes, and the apps follow when they are next online.

In `songs.txt`, `@@ number|letter|id|title` starts a song. For a new song write `@@ 0|G|0|Title`, where the letter is its English sound. `> ` indents a line, `>> ` puts a cue on the right, a Tab splits off a repeat such as `(2)`, and `%% ` is a small credit line. Never change an id.

To try the app on a computer, run `python3 -m http.server` here and open http://localhost:8000.

## Build the Android app

This is needed only when something in `android/` changes. On Ubuntu:

    sudo apt install default-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
    bash android/build.sh

Raise `versionCode` in `android/AndroidManifest.xml` first. Put the signing key files (`carol.keystore` and `password.txt`) in `android/key/`. Without them the script makes a new key, and phones will refuse that app as an update to the one already installed. Never add the key to this repository.
