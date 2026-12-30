# Steel

A minimalist Android app that limits time on your phone. An iron bar starts the day hot and cools as you use distracting apps.

**[Download the latest Steel.apk](https://github.com/KinyanjuiJonathan/Steel/raw/main/docs/Steel.apk)** (Android 8 or newer)

## What it does
- Asks "How long?" before a distracting app opens, and closes it when the time is up
- Keeps WhatsApp and calls open, with one reminder after 10 minutes
- Work Mode that stays on until time is up, with 5 minutes to end it every 3 hours, and a Kid Mode that ends only with a fingerprint can start on a schedule, and keeps games offline so adverts cannot load
- Guided electric guitar and workout sessions
- Achievements, and an analysis of your last week

Everything stays on the phone.

## Folders
| Path | What it is |
|---|---|
| `src`, `res`, `AndroidManifest.xml` | The Android app, in plain Java |
| `stubs` | Shapes of newer Android classes, used only to compile |
| `test` | Checks for the time, advert and habit rules |
| `docs` | The download page, and the iPhone web version in `docs/iphone` |

## Build
On Ubuntu:

    sudo apt install default-jdk aapt apksigner zipalign dalvik-exchange libandroid-23-java zip
    ./test.sh
    ./build.sh

The app is written to `out/Steel.apk`.

## Release a new version
1. Raise `versionCode` and `versionName` in `AndroidManifest.xml`, and commit.
2. Put `steel.keystore` in this folder. It is private and is never committed.
3. Run `./release.sh "What changed"`.

This tests and builds the app, puts it at `docs/Steel.apk`, and pushes it. Phones with Steel 2.0 or newer update themselves, and the download link and page offer the new version. Older versions stay in the history of that file.
