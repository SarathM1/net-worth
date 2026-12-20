#!/usr/bin/env python3
"""One-time import of a BalanceViewer backup into a new NetWorth Sheet (#31).

The backup and the mapping stay outside the repo; their contents go only to Google.
Format: docs/research/balanceviewer-backup-format.md. Sheet layout: docs/adr/0002-sheet-layout.md.
"""
from __future__ import annotations

from dataclasses import dataclass, field
from datetime import date, datetime, timezone
from decimal import ROUND_HALF_UP, Decimal
from zoneinfo import ZoneInfo

IST = ZoneInfo("Asia/Kolkata")

# The app's built-in Account Types (AccountType.kt): id, name, kind. Their IDs must never change.
BUILT_IN_TYPES = [
    ("savings", "Savings", "Asset"), ("fd", "Fixed Deposit", "Asset"), ("rd", "Recurring Deposit", "Asset"),
    ("mf", "Mutual Fund", "Asset"), ("stocks", "Stocks", "Asset"), ("ppf", "PPF", "Asset"), ("epf", "EPF", "Asset"),
    ("nps", "NPS", "Asset"), ("gold", "Gold", "Asset"), ("property", "Property", "Asset"),
    ("home-loan", "Home Loan", "Liability"), ("vehicle-loan", "Vehicle Loan", "Liability"),
    ("personal-loan", "Personal Loan", "Liability"), ("credit-card", "Credit Card", "Liability"),
]

class MappingError(Exception):
    """The mapping doesn't fit the backup; nothing has been written."""


EDITOR = "import-script"
BUILT_IN_IDS = {t[0] for t in BUILT_IN_TYPES}


@dataclass
class Tab:
    name: str
    rows: list
    frozen_rows: int = 1
    frozen_columns: int = 0
    hidden: bool = False


@dataclass
class Account:
    id: str
    name: str
    type_id: str
    entries: list  # (IST datetime, rupees), date order
    shares: dict = field(default_factory=dict)  # member id → percent
    archived_from: date | None = None

    @property
    def added_in(self) -> date:
        return _month(self.entries[0][0])


@dataclass
class Household:
    members: list = field(default_factory=list)  # (id, name)
    accounts: list = field(default_factory=list)
    types: list = field(default_factory=lambda: list(BUILT_IN_TYPES))  # (id, name, kind)
    snapshots: list = field(default_factory=list)  # (month, recorded_on, {account id: rupees})


def _month(d) -> date:
    return date(d.year, d.month, 1)


def _next_month(d: date) -> date:
    return date(d.year + d.month // 12, d.month % 12 + 1, 1)


def _rupees(value) -> int:
    """The app keeps whole rupees; halves round up (values are never negative)."""
    return int(Decimal(str(value)).quantize(Decimal(1), ROUND_HALF_UP))


def _entries(bv_account) -> list:
    raw = [(datetime.fromtimestamp(int(a["date"]), IST), _rupees(a["balance"])) for a in bv_account["amounts"]]
    return sorted(raw, key=lambda e: e[0])


def build(backup: dict, mapping: dict, new_id) -> Household:
    members = [(new_id(), n) for n in mapping["members"]]
    member_id = {n: i for i, n in members}
    types = list(BUILT_IN_TYPES)
    type_id = {t[0]: t[0] for t in types}
    for custom in mapping.get("customTypes", []):
        types.append((new_id(), custom["name"], custom["kind"]))
        type_id[custom["name"]] = types[-1][0]
    in_backup = {bv["name"] for bv in backup["accounts"]}
    for name in mapping["accounts"]:
        if name not in in_backup:
            raise MappingError(f"“{name}” isn’t in the backup")
    accounts = []
    for bv in sorted(backup["accounts"], key=lambda a: a["order"]):
        name = bv["name"]
        plan = mapping["accounts"].get(name)
        if plan is None:
            raise MappingError(f"“{name}” isn’t in the mapping: give it a type and owners, or \"skip\": true")
        if plan.get("skip"):
            continue
        if bv.get("assetType") == 1:
            raise MappingError(f"“{name}” is valued in coins, not rupees: set \"skip\": true")
        if plan.get("type") not in type_id:
            raise MappingError(f"“{name}”: no Account Type “{plan.get('type')}”; use a built-in ID or a customTypes name")
        owners = plan.get("owners", {})
        for member in owners:
            if member not in member_id:
                raise MappingError(f"“{name}”: “{member}” isn’t a Member; add them to members")
        if sum(owners.values()) != 100 or any(p <= 0 for p in owners.values()):
            raise MappingError(f"“{name}”: shares add up to {sum(owners.values())}%, not 100%")
        shares = {member_id[n]: p for n, p in owners.items()}
        a = Account(new_id(), bv["name"], type_id[plan["type"]], _entries(bv), shares)
        if plan.get("archive"):
            a.archived_from = _next_month(_month(a.entries[-1][0]))
        accounts.append(a)
    household = Household(members, accounts, types)
    months = sorted({_month(when) for a in accounts for when, _ in a.entries})
    for month in months:
        values, recorded = {}, None
        for a in accounts:
            inside = [(when, v) for when, v in a.entries if _month(when) == month]
            if inside:
                recorded = max(recorded or inside[-1][0], inside[-1][0])
            so_far = [v for when, v in a.entries if _month(when) <= month]
            if so_far and not (a.archived_from and month >= a.archived_from):
                values[a.id] = so_far[-1]  # unchanged Accounts carry their last value forward
        household.snapshots.append((month, recorded.date(), values))
    return household


def _text(s: str):
    return ("text", s) if s else None


def _header(*names):
    return [("text", n) for n in names]


def sheet_tabs(household: Household, pushed_at: datetime) -> list:
    name = {a.id: a.name for a in household.accounts}
    type_name = {t[0]: t[1] for t in household.types}
    member_name = dict(household.members)
    members = [_header("ID", "Name", "Order")] + [[_text(i), _text(n), ("number", k + 1)] for k, (i, n) in enumerate(household.members)]
    types = [_header("ID", "Name", "Kind", "Built-in", "Order")] + [
        [_text(i), _text(n), _text(kind), _text("Y" if i in BUILT_IN_IDS else "N"), ("number", k + 1)]
        for k, (i, n, kind) in enumerate(household.types)
    ]
    ownership = [_header("Account ID", "Account", "Member ID", "Member", "Share %")] + [
        [_text(a.id), _text(a.name), _text(m), _text(member_name[m]), ("percent", p)]
        for a in household.accounts for m, p in a.shares.items()
    ]
    accounts = [_header("ID", "Name", "Type ID", "Type", "Added in", "Archived on", "Order", "Note")] + [
        [_text(a.id), _text(a.name), _text(a.type_id), _text(type_name[a.type_id]), ("month", a.added_in),
         ("month", a.archived_from) if a.archived_from else None, ("number", i + 1), None]
        for i, a in enumerate(household.accounts)
    ]
    rows = [[("text", "Month"), ("text", "Account ID"), ("text", "Account"), ("text", "Value"), ("text", "Recorded on")]]
    for month, recorded, values in household.snapshots:
        for account_id, value in values.items():
            rows.append([("month", month), ("text", account_id), ("text", name[account_id]), ("rupees", value), ("date", recorded)])
    meta = [("schemaVersion", "1"), ("editorDevice", EDITOR), ("editorName", EDITOR), ("revision", "1"),
            ("pushedAt", pushed_at.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"))]
    # The app rewrites both people-facing tabs on its first push after restoring.
    later = "Restore this Sheet in NetWorth to fill in this tab"
    return [Tab("Overview", [[_text("NetWorth · imported from BalanceViewer · restore this Sheet in NetWorth to fill in this tab")]]), Tab("By Account", [[_text(later)]], frozen_rows=0),
            Tab("Members", members), Tab("Account Types", types), Tab("Accounts", accounts), Tab("Ownership", ownership), Tab("Snapshots", rows),
            Tab("Meta", [_header("key", "value")] + [_header(k, v) for k, v in meta], hidden=True)]


# ---- Google: the same cell formats and tab settings as the app's GoogleSheet.kt ----

SHEETS = "https://sheets.googleapis.com/v4/spreadsheets"
SCOPE = "https://www.googleapis.com/auth/drive.file"
RUPEES = '[>=10000000]"₹"#\\,##\\,##\\,##0;[>=100000]"₹"#\\,##\\,##0;"₹"#,##0'
_EPOCH = date(1899, 12, 30)  # Sheets counts days from here


def cell_json(cell, header: bool) -> dict:
    fmt = {"textFormat": {"bold": True}} if header else {}

    def number(n, kind=None, pattern=None):
        if kind:
            fmt["numberFormat"] = {"type": kind, "pattern": pattern}
        return {"numberValue": n}

    if cell is None:
        value = None
    else:
        kind, v = cell
        value = {
            "text": lambda: {"stringValue": v},
            "number": lambda: number(v),
            "rupees": lambda: number(v, "NUMBER", RUPEES),
            "month": lambda: number((v - _EPOCH).days, "DATE", "mmm yyyy"),
            "date": lambda: number((v - _EPOCH).days, "DATE", "d mmm yyyy"),
            "percent": lambda: number(v / 100, "PERCENT", "0%"),
        }[kind]()
    out = {"userEnteredValue": value} if value is not None else {}
    out["userEnteredFormat"] = fmt
    return out


def _requests(tabs: list, sheet_ids: dict) -> list:
    """One batchUpdate that sizes, fills and protects every tab, as the app's push does."""
    requests = []
    for index, tab in enumerate(tabs):
        width = max((len(r) for r in tab.rows), default=1) or 1
        sid = sheet_ids[tab.name]
        requests.append({"updateSheetProperties": {
            "properties": {"sheetId": sid, "index": index, "hidden": tab.hidden, "gridProperties": {
                "rowCount": len(tab.rows) + 1, "columnCount": width, "frozenRowCount": tab.frozen_rows, "frozenColumnCount": tab.frozen_columns}},
            "fields": "index,hidden,gridProperties(rowCount,columnCount,frozenRowCount,frozenColumnCount)"}})
        rows = [{"values": [cell_json(row[c] if c < len(row) else None, r == tab.frozen_rows - 1) for c in range(width)]} for r, row in enumerate(tab.rows)]
        requests.append({"updateCells": {"rows": rows, "fields": "userEnteredValue,userEnteredFormat", "start": {"sheetId": sid, "rowIndex": 0, "columnIndex": 0}}})
        requests.append({"addProtectedRange": {"protectedRange": {"range": {"sheetId": sid}, "warningOnly": True,
                                                                   "description": "Written by the NetWorth app: edits are overwritten"}}})
    return requests


class Google:
    """Signs in through the browser once (loopback + PKCE) with the Desktop OAuth client, then calls the APIs."""

    def __init__(self, client_file: str):
        import json
        with open(client_file) as f:
            self.client = json.load(f)["installed"]
        self.token = None

    def sign_in(self):
        import base64, hashlib, http.server, json, secrets, socketserver, urllib.parse, urllib.request, webbrowser
        verifier = secrets.token_urlsafe(64)
        challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).rstrip(b"=").decode()
        state = secrets.token_urlsafe(16)
        got = {}

        class Back(http.server.BaseHTTPRequestHandler):
            def do_GET(self):
                q = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
                if q.get("state", [None])[0] == state:
                    got.update({k: v[0] for k, v in q.items()})
                self.send_response(200)
                self.send_header("Content-Type", "text/plain; charset=utf-8")
                self.end_headers()
                self.wfile.write("NetWorth import: signed in. You can close this tab.".encode())

            def log_message(self, *args):
                pass

        class Loopback(http.server.HTTPServer):
            def server_bind(self):  # skip HTTPServer's reverse-DNS lookup, which can hang on macOS
                socketserver.TCPServer.server_bind(self)
                self.server_name, self.server_port = "127.0.0.1", self.server_address[1]

        server = Loopback(("127.0.0.1", 0), Back)
        redirect = f"http://127.0.0.1:{server.server_port}"
        url = self.client["auth_uri"] + "?" + urllib.parse.urlencode({
            "client_id": self.client["client_id"], "redirect_uri": redirect, "response_type": "code", "scope": SCOPE,
            "code_challenge": challenge, "code_challenge_method": "S256", "state": state, "prompt": "consent"})
        print("Opening Google sign-in in your browser. If it doesn't open, visit:\n" + url, flush=True)
        webbrowser.open(url)
        while "code" not in got and "error" not in got:
            server.handle_request()
        server.server_close()
        if "error" in got:
            raise SystemExit(f"Google sign-in failed: {got['error']}")
        body = urllib.parse.urlencode({"code": got["code"], "client_id": self.client["client_id"], "client_secret": self.client["client_secret"],
                                       "redirect_uri": redirect, "grant_type": "authorization_code", "code_verifier": verifier}).encode()
        with urllib.request.urlopen(self.client["token_uri"], body) as r:
            self.token = json.load(r)["access_token"]

    def call(self, method: str, url: str, body=None) -> dict:
        import json, urllib.error, urllib.request
        data = json.dumps(body).encode() if body is not None else None
        req = urllib.request.Request(url, data, method=method, headers={"Authorization": f"Bearer {self.token}", "Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            raise SystemExit(f"Google refused {method} {url.split('?')[0]}: {e.code} {e.read().decode()[:500]}")


def effective_tabs(tabs: list) -> dict:
    """The tabs as Sheets' effective values ({"n": number} / {"s": text} / null), which is what the app reads on restore."""
    def value(cell):
        j = cell_json(cell, header=False).get("userEnteredValue")
        return None if j is None else {"n": j["numberValue"]} if "numberValue" in j else {"s": j["stringValue"]}
    return {t.name: [[value(c) for c in row] for row in t.rows] for t in tabs}


def write_sheet(google: Google, title: str, tabs: list) -> str:
    created = google.call("POST", SHEETS, {
        "properties": {"title": title, "locale": "en_GB", "timeZone": "Asia/Kolkata"},
        "sheets": [{"properties": {"sheetId": i, "title": t.name}} for i, t in enumerate(tabs)]})
    ids = {s["properties"]["title"]: s["properties"]["sheetId"] for s in created["sheets"]}
    google.call("POST", f"{SHEETS}/{created['spreadsheetId']}:batchUpdate", {"requests": _requests(tabs, ids)})
    return created["spreadsheetId"]


def read_back_totals(google: Google, sheet_id: str) -> dict:
    """Month serial → total of the Snapshots tab, as the Sheet now holds it."""
    import urllib.parse
    got = google.call("GET", f"{SHEETS}/{sheet_id}/values/{urllib.parse.quote('Snapshots!A2:D')}?valueRenderOption=UNFORMATTED_VALUE")
    totals = {}
    for row in got.get("values", []):
        totals[int(row[0])] = totals.get(int(row[0]), 0) + int(row[3])
    return totals


def expected_totals(household: Household) -> dict:
    return {(month - _EPOCH).days: sum(values.values()) for month, _, values in household.snapshots}


def latest_matches_balanceviewer(backup: dict, mapping: dict, household: Household) -> bool:
    """BalanceViewer's own `balance` (its latest value) of every kept, unarchived Account equals the newest Snapshot."""
    kept = {a.name for a in household.accounts if a.archived_from is None}
    theirs = sum(_rupees(bv["balance"]) for bv in backup["accounts"] if bv["name"] in kept)
    return bool(household.snapshots) and theirs == sum(household.snapshots[-1][2].values())


def _indian(n: int) -> str:
    """₹1,23,45,678, as the app shows it."""
    head, tail = str(n)[:-3], str(n)[-3:]
    groups = []
    while len(head) > 2:
        head, groups = head[:-2], [head[-2:]] + groups
    return "₹" + ",".join(([head] if head else []) + groups + [tail])


def main(argv=None) -> None:
    import argparse, json, secrets, string
    p = argparse.ArgumentParser(description="Write a BalanceViewer backup into a new NetWorth Sheet. Keep every input outside the repo.")
    p.add_argument("--backup", required=True, help="BalanceViewer backup JSON")
    p.add_argument("--mapping", required=True, help="mapping JSON (see mapping.example.json)")
    p.add_argument("--client", help="Desktop OAuth client JSON from Google Cloud; needed unless --dry-run")
    p.add_argument("--title", default="NetWorth", help="name of the new Sheet in Drive")
    p.add_argument("--dry-run", action="store_true", help="check the mapping and count what would be written, without signing in")
    p.add_argument("--emit-tabs", metavar="PATH", help="write the tabs as JSON instead of signing in (for the app's ImportedSheetTest)")
    p.add_argument("--show-totals", action="store_true", help="print each month's total, to spot-check against BalanceViewer")
    a = p.parse_args(argv)

    with open(a.backup) as f:
        backup = json.load(f)
    with open(a.mapping) as f:
        mapping = json.load(f)
    alphabet = string.ascii_lowercase + string.digits
    try:
        household = build(backup, mapping, new_id=lambda: "".join(secrets.choice(alphabet) for _ in range(6)))
    except MappingError as e:
        raise SystemExit(f"Mapping problem: {e}")
    rows = sum(len(v) for _, _, v in household.snapshots)
    first, last = household.snapshots[0][0], household.snapshots[-1][0]
    print(f"{len(household.members)} Members, {len(household.accounts)} Accounts, {len(household.snapshots)} months "
          f"({first:%b %Y} to {last:%b %Y}), {rows} Snapshot rows.")
    print("Newest month matches BalanceViewer's latest balances." if latest_matches_balanceviewer(backup, mapping, household)
          else "WARNING: the newest month doesn't match BalanceViewer's latest balances.")
    if a.show_totals:
        for month, _, values in household.snapshots:
            print(f"  {month:%b %Y}  {_indian(sum(values.values()))}")
    if a.emit_tabs:
        with open(a.emit_tabs, "w") as f:
            json.dump(effective_tabs(sheet_tabs(household, pushed_at=datetime(2026, 12, 21, 3, 0, tzinfo=timezone.utc))), f, ensure_ascii=False, separators=(",", ":"))
        return
    if a.dry_run:
        return
    if not a.client:
        raise SystemExit("--client is needed to write the Sheet")

    google = Google(a.client)
    google.sign_in()
    sheet_id = write_sheet(google, a.title, sheet_tabs(household, pushed_at=datetime.now(timezone.utc)))
    same = read_back_totals(google, sheet_id) == expected_totals(household)
    print(("Read back: every month's total in the Sheet matches." if same else "WARNING: the Sheet's totals don't match what was written.")
          + f"\nhttps://docs.google.com/spreadsheets/d/{sheet_id}\n"
          "On the phone: Settings → Google Sheet → Use an existing Sheet…, or first-run → I’ve used NetWorth before → Use an existing Sheet…")


if __name__ == "__main__":
    main()
