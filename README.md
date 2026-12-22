# Bakerdale Carol

Malayalam Christmas carol book of St. Andrew's CSI Church, Bakerdale, Chalamattom.

Open it: https://paulalexpax.github.io/bakerdale-carols/

- `songs.txt` is the song list. The website and the Android app check it when they are online.
- After any edit, run `python3 tools/release.py`. It sorts the songs A to Z by sound, renumbers them, and updates the website's own copy.
- `android/` holds the Android app's source. The signing key is kept privately and must never be added here.
