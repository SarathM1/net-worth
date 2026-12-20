"""Backup JSON in → Sheet rows out. Every fixture here is invented."""
import itertools
import unittest
from datetime import date, datetime
from zoneinfo import ZoneInfo

import bv_import

IST = ZoneInfo("Asia/Kolkata")


def at(when: str) -> str:
    """An Amount date: epoch seconds as a string, from an IST wall-clock time."""
    return str(int(datetime.fromisoformat(when).replace(tzinfo=IST).timestamp()))


def account(name, entries, order=1, kind=0):
    return {
        "id": f"uuid-{name}", "name": name, "currency": "INR", "assetType": kind, "isNotSupportedAsset": False,
        "order": order, "balance": entries[-1][1] if entries else 0,
        "amounts": [{"id": f"{name}-{i}", "date": at(d), "balance": v, "accountBalance": v, "result": "", "curency": "INR", "note": "", "order": i}
                    for i, (d, v) in enumerate(entries)],
    }


def backup(*accounts):
    return {"accounts": list(accounts), "categories": [], "lists": [], "incomes": []}


def mapping(accounts, members=("Asha",), types=()):
    return {"members": list(members), "customTypes": list(types), "accounts": accounts}


def tabs(b, m):
    ids = (f"id{n}" for n in itertools.count(1))
    household = bv_import.build(b, m, new_id=lambda: next(ids))
    return {t.name: t for t in bv_import.sheet_tabs(household, pushed_at=datetime(2026, 12, 21, 3, 0, tzinfo=ZoneInfo("UTC")))}


def table(tab):
    """A data tab's rows as dicts keyed by header, values as plain Python."""
    header = [c[1] for c in tab.rows[0]]
    return [dict(zip(header, (c[1] if c else None for c in row))) for row in tab.rows[1:]]


def snapshots(t):
    return [(r["Month"], r["Account"], r["Value"], r["Recorded on"]) for r in table(t["Snapshots"])]


class SnapshotsTest(unittest.TestCase):
    def test_a_month_with_several_entries_keeps_the_last_dated_one(self):
        b = backup(account("Broker", [("2024-03-20 09:00", 1500), ("2024-03-05 19:00", 1000), ("2024-03-28 08:00", 1700)]))
        m = mapping({"Broker": {"type": "stocks", "owners": {"Asha": 100}}})

        self.assertEqual([(date(2024, 3, 1), "Broker", 1700, date(2024, 3, 28))], snapshots(tabs(b, m)))

    def test_unchanged_accounts_are_carried_into_later_months_and_empty_months_are_skipped(self):
        b = backup(
            account("PPF", [("2023-05-10 10:00", 500_000)], order=1),
            account("Broker", [("2023-05-02 09:00", 100), ("2023-08-14 21:00", 300)], order=2),
            account("NPS", [("2023-08-01 08:00", 70_000)], order=3),
        )
        m = mapping({n: {"type": t, "owners": {"Asha": 100}} for n, t in [("PPF", "ppf"), ("Broker", "stocks"), ("NPS", "nps")]})

        self.assertEqual([
            (date(2023, 5, 1), "PPF", 500_000, date(2023, 5, 10)),
            (date(2023, 5, 1), "Broker", 100, date(2023, 5, 10)),
            (date(2023, 8, 1), "PPF", 500_000, date(2023, 8, 14)),
            (date(2023, 8, 1), "Broker", 300, date(2023, 8, 14)),
            (date(2023, 8, 1), "NPS", 70_000, date(2023, 8, 14)),
        ], snapshots(tabs(b, m)))

    def test_an_account_that_ended_at_zero_is_archived_from_the_month_after(self):
        b = backup(
            account("FD", [("2024-02-03 10:00", 200_000), ("2024-06-11 10:00", 0)], order=1),
            account("Broker", [("2024-06-20 09:00", 900), ("2024-07-02 09:00", 950)], order=2),
        )
        m = mapping({"FD": {"type": "fd", "owners": {"Asha": 100}, "archive": True}, "Broker": {"type": "stocks", "owners": {"Asha": 100}}})
        t = tabs(b, m)

        self.assertEqual([
            (date(2024, 2, 1), "FD", 200_000, date(2024, 2, 3)),
            (date(2024, 6, 1), "FD", 0, date(2024, 6, 20)),
            (date(2024, 6, 1), "Broker", 900, date(2024, 6, 20)),
            (date(2024, 7, 1), "Broker", 950, date(2024, 7, 2)),
        ], snapshots(t))
        self.assertEqual(
            [("FD", "fd", "Fixed Deposit", date(2024, 2, 1), date(2024, 7, 1), 1), ("Broker", "stocks", "Stocks", date(2024, 6, 1), None, 2)],
            [(r["Name"], r["Type ID"], r["Type"], r["Added in"], r["Archived on"], r["Order"]) for r in table(t["Accounts"])],
        )


class HouseholdTest(unittest.TestCase):
    def test_the_mapping_gives_members_custom_types_owners_and_skips(self):
        b = backup(
            account("Bar", [("2024-01-09 10:00", 30_000)], order=1),
            account("Coins", [("2023-11-09 10:00", 2)], order=2, kind=1),
            account("Flat", [("2024-01-15 10:00", 50_00_000)], order=3),
        )
        m = mapping(
            {
                "Bar": {"type": "Metal", "owners": {"Asha": 100}},
                "Coins": {"skip": True},
                "Flat": {"type": "property", "owners": {"Asha": 60, "Ravi": 40}},
            },
            members=("Asha", "Ravi", "Kiran"),
            types=({"name": "Metal", "kind": "Asset"},),
        )
        t = tabs(b, m)

        self.assertEqual([("Asha", 1), ("Ravi", 2), ("Kiran", 3)], [(r["Name"], r["Order"]) for r in table(t["Members"])])
        types = table(t["Account Types"])
        self.assertEqual(15, len(types))
        self.assertEqual(("Metal", "Asset", "N"), (types[-1]["Name"], types[-1]["Kind"], types[-1]["Built-in"]))
        self.assertEqual(("Stocks", "Asset", "Y"), (types[4]["Name"], types[4]["Kind"], types[4]["Built-in"]))
        self.assertEqual(["Bar", "Flat"], [r["Name"] for r in table(t["Accounts"])])
        self.assertEqual(types[-1]["ID"], table(t["Accounts"])[0]["Type ID"])
        self.assertEqual(
            [("Bar", "Asha", 100), ("Flat", "Asha", 60), ("Flat", "Ravi", 40)],
            [(r["Account"], r["Member"], r["Share %"]) for r in table(t["Ownership"])],
        )
        self.assertEqual([date(2024, 1, 1)], sorted({s[0] for s in snapshots(t)}))

    def test_the_sheet_has_the_adr_tabs_in_order_and_meta_names_the_import_script(self):
        b = backup(account("Broker", [("2024-03-20 09:00", 1234.56)]))
        all_tabs = bv_import.sheet_tabs(
            bv_import.build(b, mapping({"Broker": {"type": "stocks", "owners": {"Asha": 100}}}), new_id=iter(["m1", "a1"]).__next__),
            pushed_at=datetime(2026, 12, 21, 3, 0, tzinfo=ZoneInfo("UTC")),
        )

        self.assertEqual(["Overview", "By Account", "Members", "Account Types", "Accounts", "Ownership", "Snapshots", "Meta"], [t.name for t in all_tabs])
        meta = all_tabs[-1]
        self.assertTrue(meta.hidden)
        self.assertEqual(
            {"schemaVersion": "1", "editorDevice": "import-script", "editorName": "import-script", "revision": "1", "pushedAt": "2026-12-21T03:00:00Z"},
            {r["key"]: r["value"] for r in table(meta)},
        )
        self.assertEqual(1235, table(all_tabs[6])[0]["Value"])


class MappingTest(unittest.TestCase):
    def refused(self, plan, members=("Asha",)):
        b = backup(account("Broker", [("2024-03-20 09:00", 100)]))
        with self.assertRaises(bv_import.MappingError) as e:
            bv_import.build(b, mapping(plan, members=members), new_id=iter(map(str, range(99))).__next__)
        return str(e.exception)

    def test_a_mapping_that_does_not_fit_the_backup_is_refused(self):
        self.assertIn("“Broker” isn’t in the mapping", self.refused({}))
        self.assertIn("“Broker”: shares add up to 90%", self.refused({"Broker": {"type": "stocks", "owners": {"Asha": 90}}}))
        self.assertIn("“Broker”: no Account Type “Shares”", self.refused({"Broker": {"type": "Shares", "owners": {"Asha": 100}}}))
        self.assertIn("“Broker”: “Ravi” isn’t a Member", self.refused({"Broker": {"type": "stocks", "owners": {"Ravi": 100}}}))
        self.assertIn("“Fund” isn’t in the backup", self.refused({"Broker": {"skip": True}, "Fund": {"skip": True}}))

    def test_a_crypto_account_must_be_skipped_as_its_values_are_coins_not_rupees(self):
        b = backup(account("Coins", [("2023-11-09 10:00", 2)], kind=1))
        with self.assertRaisesRegex(bv_import.MappingError, "“Coins” is valued in coins"):
            bv_import.build(b, mapping({"Coins": {"type": "stocks", "owners": {"Asha": 100}}}), new_id=iter(map(str, range(9))).__next__)


class SheetsRequestTest(unittest.TestCase):
    def test_cells_are_written_as_the_app_writes_them(self):
        self.assertEqual({"userEnteredValue": {"numberValue": 45627}, "userEnteredFormat": {"numberFormat": {"type": "DATE", "pattern": "mmm yyyy"}}},
                         bv_import.cell_json(("month", date(2024, 12, 1)), header=False))
        self.assertEqual({"userEnteredValue": {"numberValue": 45644}, "userEnteredFormat": {"numberFormat": {"type": "DATE", "pattern": "d mmm yyyy"}}},
                         bv_import.cell_json(("date", date(2024, 12, 18)), header=False))
        self.assertEqual({"userEnteredValue": {"numberValue": 0.6}, "userEnteredFormat": {"numberFormat": {"type": "PERCENT", "pattern": "0%"}}},
                         bv_import.cell_json(("percent", 60), header=False))
        self.assertEqual(bv_import.RUPEES, bv_import.cell_json(("rupees", 5), header=False)["userEnteredFormat"]["numberFormat"]["pattern"])
        self.assertEqual({"userEnteredValue": {"stringValue": "ID"}, "userEnteredFormat": {"textFormat": {"bold": True}}},
                         bv_import.cell_json(("text", "ID"), header=True))
        self.assertEqual({"userEnteredFormat": {}}, bv_import.cell_json(None, header=False))


if __name__ == "__main__":
    unittest.main()
