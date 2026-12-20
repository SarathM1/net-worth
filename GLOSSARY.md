# NetWorth

A family net-worth tracker: one person records what the household owns and owes, month by month, in Indian rupees (INR).

## People

**Household**:
The family as a whole; the top-level unit whose net worth is tracked.
_Avoid_: Family account, group

**Member**:
A person in the Household who can own Accounts.
_Avoid_: User, profile, person

## Holdings

**Account**:
One thing that holds value or debt (a bank account, mutual fund, gold, property, a home loan), owned by one Member or jointly.
_Avoid_: Holding, investment, item

**Asset**:
An Account whose value adds to net worth.

**Liability**:
An Account whose value subtracts from net worth (a loan, a credit-card balance).
_Avoid_: Debt account, negative asset

**Account Type**:
The kind of an Account (Fixed Deposit, Mutual Fund, Home Loan…), which also fixes whether it is an Asset or a Liability. Either built-in or custom (added by the user).
_Avoid_: Category, class

**Joint Account**:
An Account owned by more than one Member; it counts in full toward the Household's net worth.

**Ownership Share**:
The percentage of a Joint Account that counts toward one owning Member's net worth; equal split by default.
_Avoid_: Split, stake

**Archived Account**:
An Account no longer included in new Snapshots (sold, closed, paid off) but kept in every past Snapshot it appears in.
_Avoid_: Deleted account, inactive account

## Measurement

**Snapshot**:
The recorded values of every non-archived Account for one calendar month. There is at most one per month; recording again in the same month replaces it. Months with no Snapshot stay empty; Snapshots are kept forever and past ones can be corrected.
_Avoid_: Entry, record, update

**Net worth**:
Total Assets minus total Liabilities in a Snapshot, for one Member or for the whole Household.

## Storage

**Sheet**:
The Google Sheet that mirrors all of the Household's data. The app writes it in full and restores from it; it is not edited by hand, and hand edits are overwritten on the next push.
_Avoid_: Spreadsheet, backup, database

**Editing device**:
The one phone currently allowed to write to the Sheet, recorded in the Sheet by device ID and an editable device name. Restoring on another phone makes that phone the Editing device; the old one becomes stale and stops pushing.
_Avoid_: Primary device, master device
