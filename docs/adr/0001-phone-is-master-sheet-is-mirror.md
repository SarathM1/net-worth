# 1. The phone is the system of record; the Sheet is a full mirror

Date: 2026-12-20 · Status: accepted · Decided in [Is the Google Sheet the master copy, or a backup of data stored on the phone?](https://github.com/SarathM1/net-worth/issues/3)

## Context

One person edits. The data is small: about 30 Accounts × 12 months × 20 years ≈ 7,200 Snapshot rows. With `drive.file`, any install of the app can re-find its own Sheet after a reinstall or on a new device ([spike results](https://github.com/SarathM1/net-worth/issues/9)). Family members only view the Sheet.

## Decision

- **The phone is the master.** Members, Accounts, Account Types, Ownership Shares and Snapshots live in a Room database. Settings, the Sheet ID and push status live in DataStore. No Google tokens are stored (Play services holds them). Storage is app-private with Android file-based encryption and no app-level encryption.
- **The Sheet is a full mirror.** Every push rewrites all app-managed tabs in one batch call: idempotent and self-healing. The app wins over hand edits. The tabs get warning-only protection, and Sheets' version history is the safety net.
- **Saving never waits on the network.** Save commits locally. A WorkManager job (network-constrained, retrying) pushes to the Sheet. A status line shows "Saved to Sheet · time" or "Not in Sheet yet". It becomes a banner when the user must act (sign in again; Sheet trashed, so restore from trash or create new; Sheet missing, so recreate).
- **One Editing device.** A hidden meta tab holds `editorDevice` (random ID per install), `editorName` (editable, pre-filled from `Settings.Global.DEVICE_NAME`, else manufacturer + model), `revision` and `pushedAt`. Before each push the app checks that the meta still names this phone's `editorDevice`, the ID only this install has. (A later `revision` under its own ID is its own push whose reply got lost, not another phone.) If another device is named, it is stale: it does not push, and offers Restore from Sheet or Overwrite Sheet (behind a confirmation).
- **Restore.** On an empty database, the app finds its own newest non-trashed Sheet and offers Restore or Start fresh. Google's picker ("Use an existing Sheet…") is the fallback. Restoring names the device and makes it the Editing device.
- **No Android backup.** `allowBackup="false"` plus `dataExtractionRules` excluding everything from cloud backup and device transfer. The Sheet is the only restore path.

## Consequences

- Screens work offline and instantly. The Sheet can lag behind the phone until the next successful push.
- Hand edits to the Sheet are not input, and are lost on the next push except through version history.
- Two phones can't edit side by side. Switching phones is an explicit takeover.
- If full rewrites ever get slow, writing only changed months is an optimisation that needs no change to this model.
