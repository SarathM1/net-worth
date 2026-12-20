# NetWorth — project memory

Family net-worth tracker for Android: Kotlin + Jetpack Compose (Material 3), single `:app` module.
Repo: https://github.com/SarathM1/net-worth (public). Planning happens via `/wayfinder` on GitHub Issues.

## Target device (primary test phone)
- **Vivo X300 FE** — 8 GB RAM, Snapdragon 8 Gen 5 (64-bit only, Adreno 829 GPU)
- Display: 6.31" LTPO AMOLED, **1216 × 2640 px**, ~460 ppi, 1–120 Hz
- OS: **Android 17 (API 37)** on vivo OriginOS
- Compose sizing at density 480 (3×): screen ≈ **405 × 880 dp** — the `@Preview` uses this.

## SDK / build config (keep in sync with the device)
- `compileSdk` = API 37.2 (`release(37) { minorApiLevel = 2 }`) — AndroidX/Compose libs require ≥ 37.1
- `targetSdk` = 37, `minSdk` = 31 (Android 12+, so dynamic color is always available)
- `abiFilters` = `arm64-v8a` only
- Edge-to-edge is mandatory (target ≥ 35): keep `enableEdgeToEdge()` and respect insets (`Scaffold` padding / `WindowInsets`).
- Versions live in `gradle/libs.versions.toml`: AGP 9.5.3 (built-in Kotlin — do **not** add `org.jetbrains.kotlin.android`), Kotlin 2.5.0, Compose BOM 2026.12.00, Gradle 9.9.4.
- `applicationId` is `io.github.sarathm1.networth` (permanent); debug builds use the `.debug` suffix and their own Sheet. Release is sideloaded over ADB and signed with secrets from `pass` — see `docs/adr/0004-sideloaded-release-signed-via-pass.md`.

## Toolchain on this Mac (Apple Silicon, 24 GB, also runs LM Studio)
- JDK: Android Studio's bundled JBR (`JAVA_HOME` set in `~/.zshrc`)
- SDK: `~/Library/Android/sdk` (`ANDROID_HOME`); `adb`, `emulator`, `sdkmanager` on PATH
- Gradle heap capped at 4 GB in `gradle.properties` to leave RAM for the local LLM; config cache + build cache on.
- Emulator matching the phone: **`Vivo_X300_FE_API_37`** (1216×2640, 480 dpi, Android 17.2 Play image, 4 GB RAM, host GPU). RAM is 4 GB rather than the phone's 8 GB to spare the Mac.

## Google Cloud / OAuth
- Project `house-hunt` (External, **In production**, unverified — see `docs/adr/0003-oauth-in-production-unverified.md`). Only scope: `drive.file`.
- Android OAuth clients: **debug** = package `io.github.sarathm1.networth.debug` + this Mac's debug SHA-1 (`51:78:D9:2F:…:56`); **release** ("NetWorth release") = package `io.github.sarathm1.networth` + release SHA-1 `BC:96:56:E8:22:C7:6F:6C:E4:8A:74:EA:0E:71:87:57:A7:B7:58:3A`.
- Release keystore: only in `pass` (`networth/release-keystore/{jks,store-password,key-password}`, alias `networth`, PKCS12, valid to 2076); an encrypted backup tar is kept with the GPG key in Bitwarden. Losing it means the installed app can't be updated (uninstall + restore from the Sheet).
- Consent-screen pages are served by GitHub Pages from `/docs` (`index.html`, `privacy.html`) — keep them online; never upload a logo (triggers verification).

## Common commands
```sh
./gradlew assembleDebug                 # build
./gradlew testDebugUnitTest             # JVM unit tests
./gradlew installDebug                  # install the .debug build on connected device/emulator
adb shell am start -n io.github.sarathm1.networth.debug/io.github.sarathm1.networth.MainActivity
scripts/install-release.sh              # signed release → phone (reads `pass`; one pinentry prompt; no config cache)
emulator -avd Vivo_X300_FE_API_37 &     # start the matched emulator
adb logcat --pid=$(adb shell pidof io.github.sarathm1.networth.debug)
adb exec-out screencap -p > shot.png
```

## Running on the real phone (vivo specifics)
- Enable Developer options: Settings → About phone → tap the software version 7 times.
- In Developer options enable **USB debugging**; on vivo also enable **"Install via USB"** / **"USB debugging (security settings)"** if shown, or installs fail.
- Wireless: Developer options → Wireless debugging → Pair with code, then `adb pair <ip:port>` and `adb connect <ip:port>`.
- OriginOS kills background work aggressively: test WorkManager/foreground services on the real phone, not only the emulator, and expect users to need to allow "background activity" for the app.

## Traceability (code → commits → tickets)
- Every change belongs to a GitHub issue. Build tickets are sub-issues of [Build spec: NetWorth v1](https://github.com/SarathM1/net-worth/issues/19); a bug fix gets its own issue first.
- Branch per ticket: `ticket/<n>-<slug>`. PR body: `Closes #<n>`.
- **Every commit message ends with a `Refs #<n>` trailer** (or `Closes`/`Fixes #<n>`). The `commit-msg` hook in `.githooks/` rejects commits without one; enable it once per clone with `git config core.hooksPath .githooks`.
- To find a ticket's commits run `git log --grep '#<n>'`. To trace a line back, follow `git blame` → commit → ticket.
- Build test-first (`/tdd`) at the seams agreed in the build spec.

## Agent skills

### Issue tracker

GitHub Issues on `SarathM1/net-worth` via the `gh` CLI; `/wayfinder` maps and tickets live there (not in local markdown). See `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` + `docs/adr/` at the repo root, created lazily by `/domain-modeling`. See `docs/agents/domain.md`.

### Installed skill packs

- Google's official Android skills: plugin `android-skills@android-skills` (project scope, `.claude/settings.json`).
- Vendored in `.claude/skills/`: rcosteira79/android-skills (Compose, data layer, coroutines/flows, testing, UX…) and wshobson's `mobile-android-design`. See `.claude/skills/VENDORED.md`.
- Planning/engineering workflow: mattpocock-skills (`/wayfinder`, `/grilling`, `/domain-modeling`, `/prototype`, `/research`, `/tdd`, …).
