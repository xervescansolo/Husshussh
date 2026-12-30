# Nyxoraz — Android Client Overlay & Audio Studio

Nyxoraz is an independent Android client overlay based on **Microcord** (`dev.mantikafasi.manticord`), configured with its own package identity (`dev.nyxoraz.client`), dark/purple theme tokens, custom launcher icon, Audio Studio DSP engine, unit tests, and GitHub Actions CI workflow.

## Upstream Requirement (Important)

The public GitHub mirror (`https://github.com/microcord/microcord`) is a **source-only mirror** and explicitly omits the recovered Discord resources, native libraries, signing key, and Firebase config required to compile a standalone APK:

- `app/src/main/jniLibs/**` (native WebRTC libraries)
- `third_party/webrtc-discord-333.5` (native voice runtime)
- Recovered Discord assets, images, fonts, sounds, and resource XML
- Development signing key and optional `app/google-services.json`

To compile a full runnable Nyxoraz APK, merge these overlay files into a complete checkout of the upstream repository (`https://git.hoodnet.work/microcord/microcord`) inside your own fork (`https://github.com/xervescansolo/Nyxoraz`). Never commit credentials, signing keys, or private tokens.

## Integration Checklist

1. Clone the complete upstream Microcord checkout (with `.git` history intact; build identity and `versionCode` are derived from Git).
2. Copy the files from this overlay into the repository root without altering the original upstream remote.
3. Update `app/build.gradle.kts` to set `applicationId = "dev.nyxoraz.client"` so Nyxoraz installs side-by-side with Microcord (`dev.mantikafasi.manticord`) with independent app data.
4. Connect `AudioEngine.processPcm16(...)` directly into Microcord's existing WebRTC microphone capture callback (do **not** open a competing `AudioRecord`).
5. Build with JDK 21, Android SDK Platform 37, and Build Tools 36.0.0 using the documented wrapper script:

```bash
bash scripts/build.sh :app:testDebugUnitTest
bash scripts/build.sh :app:lintDebug
bash scripts/build.sh :app:assembleDebug
```

Expected debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Audio Studio Signal Chain

`Input Gain` → `Noise Suppression` → `Noise Gate` → `3-Band EQ` → `De-Esser` → `Compressor` → `Saturation` → `Output Limiter (-0.3 dBFS safety ceiling)`

## Attribution & License

Original Microcord code is licensed under **AGPL-3.0-only**. Recovered Discord assets, WebRTC native libraries (`BSD 3-Clause`), `discord_protos`, and third-party libraries retain their respective ownership and licenses. Nyxoraz is not affiliated with or endorsed by Discord Inc.
