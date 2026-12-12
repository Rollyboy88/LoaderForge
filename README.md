# LoaderForge

LoaderForge is an on-device APK customiser for Android game loaders. It lets you rebrand a loader without a PC:

- App name and launcher logo
- Panel / API links (DEX text replacement)
- Dimensions and overall UI scale
- Colour resources and hard-coded XML colours
- Background / drawable images
- String resources and hard-coded layout text
- Fonts
- Signing with the built-in key or your own JKS/PKCS12 keystore

Everything runs locally on the phone. The editor unpacks and rebuilds the APK with
[ARSCLib](https://github.com/REAndroid/ARSCLib), uses smali/dexlib2 for DEX changes,
and signs the result with apksig.

## Build

GitHub Actions builds the signed APK on every push:

```
Actions -> Build LoaderForge APK -> Artifacts -> LoaderForge-APK
```

Local build:

```bash
./gradlew :app:assembleRelease
```

## Signing key

The app ships with a test signing key (`loaderforge`, password `loaderforge123`).
Use your own keystore in the Build tab when you need to update an app that was
signed with a different key (for example `beat.jks`).
