# LoaderForge

**Rebrand Android game loaders directly on your phone.** LoaderForge opens an APK,
lets you change its name, panel link, colours, text, logo, background, fonts and
overall UI size, then rebuilds and signs a fresh APK — no PC required.

## Download

Builds are produced by GitHub Actions on every push:

- **Actions** → *Build LoaderForge APK* → latest run → **Artifacts** → `LoaderForge-APK`
- Or open **Releases** for a direct `app-release.apk` download.

## Features

| Area | What you can change |
| --- | --- |
| Brand | App name (manifest label + `app_name` string), launcher logo |
| All | Package rename (optional) + find & replace everywhere: string resources, DEX, assets, XML and native `.so` strings. BGMI/ACE host gate: renamed packages must start with `com.google.` (e.g. `com.google.codexmaster`) — any other name makes the game SIGBUS-crash ~25s after launch |
| Popup | Only when detected: popup title/menu texts, horizontal/vertical size, border/background/text colours, popup text style, game-screen overlay watermark & expiry colours |
| Preview | Live View & Edit: tap/drag layout elements (including background containers), instant text/border/background colour, size/style preview, hide element, drag position and zoom per element |
| Brand | Animations switch removes view/layout animations and hides Lottie views; background song (MP3/OGG) loops on loader screens and stops when the game launches or the app leaves foreground; optional thin GET KEY button under LOGIN that opens your Telegram channel link |
| Text | Every string resource, every label/hint/text attribute in layouts |
| Colours | Colour resources and hard-coded XML colours, with colour picker |
| Media | Any drawable image, background, or font file |
| Size | Global dp/sp scale for dimen resources and layout dimensions |
| Style | Force normal / bold / italic / bold-italic on text widgets |
| Output | Built-in signing key or your own JKS / PKCS12 keystore, install & share |

Everything happens on-device:

- [ARSCLib](https://github.com/REAndroid/ARSCLib) — `resources.arsc`, binary XML, DEX string pool
- smali / dexlib2 — fallback DEX rebuild when the string pool cannot be edited
- apksig — APK Signature Scheme v1 + v2 + v3

## Usage

1. Install the APK and open LoaderForge.
2. Tap **Grant files access** (all-files access is needed to read `MT2/apks` and
   write the rebuilt APK).
3. **Open** → choose a loader APK, or tap one from the detected list.
4. Use the **Brand**, **Text**, **Colours**, **Media**, **Links** tabs.
5. **Build** → set the output folder, pick a signing key, tap **Build & sign APK**.
6. Install the result, or share it.

### Updating a loader that is already installed

Android only installs an update when the signing key matches. Loaders signed with
the Beat/X POWER key must be rebuilt with `beat.jks`:

- **Build** → **Custom keystore** → **Use beat.jks**
- Path `/storage/emulated/0/MT2/apks/beat.jks`, alias `beat`,
  password `beat123`

The bundled test key (`loaderforge` / `loaderforge123`) is only for fresh
installs. It is embedded in the app and must not be treated as a secret.

### Panel URLs

Use **Links** to find the loader's API host, tap **Use**, enter the new URL and
add the replacement. Equal-length DEX strings are patched in place; longer or
shorter ones go through the DEX string pool (fast) with a smali rebuild as a
fallback.

### Notes

- `.9.png` files should only be replaced with proper nine-patch images. PNG/JPG
  replacements are resized to the original drawable dimensions.
- Some protected APKs may not load; LoaderForge reports the error instead of
  writing a broken file.
- Keep a backup of the original APK.

## Build locally

```bash
./gradlew :app:assembleRelease
```

APK output: `app/build/outputs/apk/release/app-release.apk`.

## License

For personal loader customisation. You are responsible for respecting the
licences and terms of the APKs you modify.
