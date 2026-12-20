# 4. Sideloaded release APK, permanent app ID, separate debug build, signing secrets in `pass`

Date: 2026-12-20 · Status: accepted · Decided in [How is NetWorth built, signed and installed on the owner's phone?](https://github.com/SarathM1/net-worth/issues/13)

## Context

Only the owner installs NetWorth. The phone is the master copy of the data (ADR 0001), so a development build must never be able to overwrite the real data. Changing the app ID or losing the signing key effectively makes a new app with a new OAuth client.

## Decision

- **Install by sideloading over ADB.** A signed release APK is installed from the Mac over USB or wireless ADB (`./gradlew installRelease`). There's no Google Play. Updates install the same way and keep the phone's data as long as the signing key stays the same.
- **The app ID `io.github.sarathm1.networth` is permanent.**
- **Debug builds are isolated:**
  - `applicationIdSuffix = ".debug"` gives `io.github.sarathm1.networth.debug`, which installs alongside the release app.
  - Debug builds use their own Sheet: Drive `appProperties` tag `networth=household-debug`, default name "NetWorth (debug)". So a debug build can never find the real Sheet and become its Editing device.
  - The existing debug OAuth client's package is changed to `…networth.debug`.
- **Signing secrets live in `pass` (GnuPG key `E4B607E40B515DAD`):**
  - `networth/release-keystore/store-password` and `networth/release-keystore/key-password`.
  - `networth/release-keystore/jks`, the keystore base64-encoded.
  - Gradle reads them with `pass show` lazily, only for release tasks, and writes the keystore to a temporary file only while signing. Debug builds never touch `pass`.
  - Nothing secret goes in the repo or `gradle.properties`. `.gitignore` adds `*.jks`, `*.keystore` and `keystore.properties`.
  - `pinentry-mac` shows the passphrase prompt for builds.
- **Backup** is the GPG private key plus its passphrase (kept in the owner's password manager) and `~/.password-store`.
- **Release OAuth Android client.** It's created in the first build task, together with the keystore: package `io.github.sarathm1.networth` and the release key's SHA-1.

## Consequences

- **Losing the key or the GPG key** means updates can't be installed over the old app. Recovery is to uninstall, reinstall and use Restore from Sheet (ADR 0001). That's a nuisance, not data loss.
- **Each release build** needs the Mac, the cable or wireless ADB, and the GPG passphrase.
- **If distribution ever moves to Play,** this ADR is replaced. The app ID can stay.
