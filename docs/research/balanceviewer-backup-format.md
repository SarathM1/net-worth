# BalanceViewer backup format, and how it maps to NetWorth

Research for [What's in the BalanceViewer backup, and how does it map to NetWorth's model?](https://github.com/SarathM1/net-worth/issues/17). This page describes **the file format only**. The owner's own accounts, counts and dates are kept privately outside the repo (`~/.networth-private/balanceviewer-schema.md`) and are never committed. All example values here are invented.

## Structure

A single JSON object:

```
{ accounts: Account[], categories: Category[], lists: List[], incomes: [] }
```

| Entity | Fields (type) | Notes |
|---|---|---|
| **Account** | `id` (UUID string), `name` (string), `currency` (string), `assetType` (int), `isNotSupportedAsset` (bool), `order` (int), `balance` (number), `amounts` (Amount[]) | `balance` equals the latest-dated Amount, so it's derived. `order` is the display order, with gaps. |
| **Amount** (nested in Account) | `id` (UUID), `date` (string), `balance` (number), `accountBalance` (number), `result` (string), `curency` [sic] (string), `note` (string), `order` (int) | Belongs to the Account it's nested under. There's no account-ID field. |
| **List** | `id`, `name`, `order`, `accounts` (Account IDs) | User groupings. An Account can be in several Lists. |
| **Category** | `id`, `name`, `order` | Used by the income feature only. Nothing refers to it. |
| **incomes** | array | Income tracking. Not relevant. |

- **`assetType`:** `0` means a manual balance in INR, and `1` means a crypto holding.
- **Crypto values** are in coin units, and `currency` holds a code like `ETH.ETHEREUM`.
- **`isNotSupportedAsset`** is a flag.

## Values over time

- **An Amount is an absolute value at a point in time,** not a transaction.
- **`date`** is Unix epoch **seconds** stored as a string (e.g. `"1700000000"`), with no time zone. It's the moment of entry, so the importer should bucket into months using `Asia/Kolkata`.
- **Entries are irregular:** any day of the month, possibly several in one month or one day, and possibly none for months at a time.
- **`order`** is the order entries were made, not date order, and it can repeat. **Sort by `date`.**
- **`result`** (a formatted change, e.g. `"+ ₹ 1234.00"`) and **`accountBalance`** (the previous balance, stored when an entry was saved) can be worked out from the values. Ignore both.
- **Values** are mostly integers, but can have decimals.

## What isn't in the file

- No Account Type, and no Asset/Liability kind.
- No people, owners or joint shares. Lists named after a person are only a hint.
- No archived or closed flag. "Ended at 0" or "stopped being updated" are only hints.

## Mapping onto NetWorth (ADR 0002 tabs)

| BalanceViewer | NetWorth | Notes |
|---|---|---|
| (none) | **Member** | Created by the owner. |
| Account `name`, `order` | **Account** (Name, Order) | New NetWorth IDs. The BalanceViewer UUID is only needed during import. |
| (inferred from the name) | **Account Type** | Mapped by hand to a built-in or custom type. |
| (none) | **Ownership** | Default is one Member at 100%. |
| The month's Amount `balance` | **Snapshot** (Month, Account ID, Value) | Month = the 1st of the IST calendar month of `date`. Which Amount to use, and what to do with gaps, are decided in the import ticket. |
| (inferred) | Account **Archived on** | For accounts that ended at 0 or stopped being updated. |
| List, Category, `result`, `accountBalance`, `curency`, `isNotSupportedAsset` | dropped | |

## Questions for the import decision

1. **Several values in one month:** use the last-dated, the first, or an average?
2. **A month where an Account has no value:** carry the last value forward, or leave the Account out of that Snapshot? The glossary says a Snapshot holds every non-archived Account.
3. **Months with no data for any Account:** leave them empty?
4. **Where imported history starts,** if early years are sparse.
5. **Owners and joint shares** for each imported Account.
6. **Account Types** for holdings with no built-in match, and what to do with crypto valued in coin units.
7. **Which imported Accounts to archive,** and from which month.
