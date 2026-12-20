# BalanceViewer import (one time)

Writes the history from a BalanceViewer backup into a **new** NetWorth Sheet, which the phone then restores. See [#31](https://github.com/SarathM1/net-worth/issues/31) and the decisions in [#18](https://github.com/SarathM1/net-worth/issues/18). Only Python 3.11+ is needed, with no packages.

**No real data goes in this folder.** The backup, the mapping and the OAuth client file stay outside the repo (e.g. `~/.networth-private/`, mode 600). `.gitignore` refuses JSON here except the example. The script sends their contents only to Google.

## What it does

- **Values:** one value per Account per IST month, the last-dated entry. Values are rounded to whole rupees.
- **Months:** only months with at least one real entry, from the earliest.
- **Carry forward:** an open Account with no entry in a month keeps its last value.
- **Archive:** an Account marked `"archive": true` is archived from the month after its last entry.
- **Skip:** an Account marked `"skip": true` is left out. Crypto, valued in coins, must be skipped.
- **Layout:** tabs follow [ADR 0002](../../docs/adr/0002-sheet-layout.md), and Meta's editor is `import-script`. Overview and By Account are filled in by the app on its first push after restoring.

## Mapping

Copy `mapping.example.json` and name every Account in the backup.

- **`type`** is a built-in type ID (`savings fd rd mf stocks ppf epf nps gold property home-loan vehicle-loan personal-loan credit-card`) or a `customTypes` name.
- **`owners`** gives shares in whole percent, adding up to 100.
- **`members`** lists every Member in order, including ones with no Accounts.

## Run

```sh
cd tools/balanceviewer-import
python3 -m unittest                     # synthetic fixtures only
python3 bv_import.py --backup ~/.networth-private/backup.json --mapping ~/.networth-private/import-map.json --dry-run --show-totals
python3 bv_import.py --backup … --mapping … --client ~/.networth-private/client_secret_….json
```

The last command opens Google sign-in in the browser, using the Desktop OAuth client of project `house-hunt` with the `drive.file` scope. It then:

1. creates the Sheet;
2. reads its Snapshots back and checks every month's total;
3. prints the link.

## Restore it on the phone

The Sheet isn't tagged as the app's, so pick it in one of two ways:

- first-run: **I've used NetWorth before → Use an existing Sheet…**
- Settings: **Google Sheet → Use an existing Sheet…**

The phone restores it and rewrites it as its own.

## The sample

`sample/` holds an invented backup and mapping. The app's `ImportedSheetTest` restores the script's output for it:

```sh
python3 bv_import.py --backup sample/backup.json --mapping sample/mapping.json --emit-tabs ../../app/src/test/resources/imported-sample-tabs.json
```

Regenerate it whenever the script's output changes.
