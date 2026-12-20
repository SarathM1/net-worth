# 2. Sheet layout: people-facing tabs first, then long-form data tabs keyed by stable IDs

Date: 2026-12-20 · Status: accepted · Decided in [How is the Sheet laid out?](https://github.com/SarathM1/net-worth/issues/4) · Builds on [ADR 0001](0001-phone-is-master-sheet-is-mirror.md)

## Context

The Sheet is a full mirror that the app rewrites on every push, and it's the only restore source (ADR 0001). Two readers use it: the app, which rebuilds its database from the Sheet without losing anything, and family members, who only read it in a browser.

## Decision

**The file.** Default name "NetWorth", and the user can rename it. The app finds it by the Drive `appProperties` tag `networth=household` (private to this OAuth client), never by name. Google's picker is the fallback. Locale `en_GB` (the Sheets API refuses `en_IN`; British English gives English month names and day-first dates, and the ₹ amounts carry their own Indian-grouping number format), time zone `Asia/Kolkata`.

**Tabs, in order:**

| # | Tab | For | Columns / contents |
|---|---|---|---|
| 1 | Overview | people | Header line: "NetWorth · updated ‹pushedAt› from ‹editorName› · written by the app, edits are overwritten". One line chart of Household net worth over all months, created once over a fixed range. Then one row per recorded month, newest first: Month, Net worth, Change, Assets, Liabilities, then one column per Member (Ownership Shares applied). Months with no Snapshot are skipped, and the change is measured across the gap. |
| 2 | By Account | people | One row per Account, grouped Assets → Liabilities, then by Account Type, with owner(s) shown. One column per month, newest on the left. Archived Accounts stay, blank after the month they were archived. |
| 3 | Members | data | ID, Name, Order |
| 4 | Account Types | data | ID, Name, Kind (Asset/Liability), Built-in (Y/N), Order. Built-in types are written too. |
| 5 | Accounts | data | ID, Name, Type ID, Type, Added in, Archived on, Order, Note |
| 6 | Ownership | data | Account ID, Account, Member ID, Member, Share %. One row per owner, so a Joint Account has several. |
| 7 | Snapshots | data | Month, Account ID, Account, Value, Recorded on. Long form: one row per month per Account. Empty months have no rows. "Recorded on" is the same on every row of that month and is updated when the month is replaced. |
| 8 | Meta (hidden) | app | key / value: schemaVersion, editorDevice, editorName, revision, pushedAt |

**Rules:**
- **IDs are what count on restore.** IDs are short and random (e.g. `a7k2`), in the first column of each data tab. Name columns beside them are for people only and are ignored on restore, so renaming never breaks history.
- **Real values, not text.** Month is a date (the 1st of the month) shown as `Dec 2026`. Values are numbers in rupees (up to 2 decimals) with a custom Indian-grouping ₹ format. Liabilities are stored as positive numbers; the sign comes from the Account Type's Kind. Share is a percentage.
- **No formulas on people-facing tabs.** The app writes plain values, so the Sheet always matches the app.
- **Full rewrite.** Every tab is rewritten on each push and has warning-only protection (ADR 0001). The chart survives because its range is fixed: Overview always keeps 1,200 rows (a hundred years of months), so the grid never shrinks under the chart. The chart covers Month and Net worth over all of them, with the domain reversed so time runs left to right. It sits in spare columns beside the table, and blank rows aren't plotted. (Added in [#38](https://github.com/SarathM1/net-worth/issues/38).)
- **Layout changes go through `schemaVersion`,** which tells a newer app how to migrate an older Sheet.
- **Readable on a phone.** Each tab's header row is frozen, and on By Account so is the Account column. Overview's columns start with Month, Net worth and Change so they fit on a phone screen. (Added from [How do family members get view access to the Sheet?](https://github.com/SarathM1/net-worth/issues/11).)
- **Sharing is done by hand in Drive, not by the app.** Viewers see every tab with Drive's defaults. The app's only link to sharing is an "Open Sheet in Drive" link in Settings.

## Consequences

- New or archived Accounts never change the columns of a data tab. Only the By Account grid and the Member columns on Overview grow.
- Twenty years is about 7,200 Snapshot rows and a By Account grid of about 240 columns, well within Sheets' limits.
- Because people-facing tabs are values, nothing the family sees can drift from the app's numbers, but nothing recalculates if someone edits a cell.
