import os
import sqlite3
import time
from contextlib import closing

import requests

# Writable path for Android (Chaquopy sets HOME to the app's files directory)
DB_PATH = os.path.join(os.environ.get("HOME", "."), "currency_engine.db")
API_URL = "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1"
MAX_AGE_SECONDS = 24 * 60 * 60  # the API publishes new rates once a day

base_currency = "eur"


def initialize(default_base):
    global base_currency
    base_currency = default_base.lower()
    with closing(get_db_connection()) as conn, conn:
        conn.execute("""
            CREATE TABLE IF NOT EXISTS currencies (
                code TEXT PRIMARY KEY,
                name TEXT,
                rate REAL,
                selected INTEGER
            )
        """)
        conn.execute("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value REAL)")


def get_db_connection():
    return sqlite3.connect(DB_PATH)


def get_db_count():
    """Returns the number of currencies in the DB."""
    with closing(get_db_connection()) as conn:
        return conn.execute("SELECT COUNT(*) FROM currencies").fetchone()[0]


def needs_sync():
    """True if the rates were never downloaded, or are more than a day old."""
    with closing(get_db_connection()) as conn:
        row = conn.execute("SELECT value FROM meta WHERE key = 'last_sync'").fetchone()
    if row is None:
        return True
    age = time.time() - row[0]
    return age < 0 or age >= MAX_AGE_SECONDS


def fetch_json(path):
    response = requests.get(f"{API_URL}/{path}", timeout=10)
    response.raise_for_status()
    return response.json()


def populate_database():
    """
    Downloads names and rates. Keeps the user's selection.
    Returns the number of currencies, or 0 on failure (cached rates are kept).
    """
    try:
        names = fetch_json("currencies.json")
        rates = fetch_json(f"currencies/{base_currency}.json")[base_currency]
        rows = [
            (code.lower(), name, rates.get(code), int(code.lower() == base_currency))
            for code, name in names.items() if name
        ]
        with closing(get_db_connection()) as conn, conn:
            conn.executemany(
                """
                INSERT INTO currencies (code, name, rate, selected) VALUES (?, ?, ?, ?)
                ON CONFLICT(code) DO UPDATE SET name = excluded.name, rate = excluded.rate
                """,
                rows
            )
            conn.execute(
                "INSERT OR REPLACE INTO meta (key, value) VALUES ('last_sync', ?)",
                (time.time(),)
            )
        return len(rows)
    except Exception as e:
        print(f"Error populating DB: {e}")
        return 0


def to_dicts(rows):
    return [{"code": r[0], "name": r[1], "rate": r[2], "selected": r[3]} for r in rows]


def get_filtered_currencies(query=None):
    """Returns the selected currencies first, then those matching the query (or all)."""
    search = f"%{(query or '').lower()}%"
    with closing(get_db_connection()) as conn:
        return to_dicts(conn.execute(
            """
            SELECT code, name, rate, selected
            FROM currencies
            WHERE selected = 1 OR LOWER(code) LIKE ? OR LOWER(name) LIKE ?
            ORDER BY selected DESC, name ASC
            """,
            (search, search)
        ))


def toggle_currency_selection(code, is_selected):
    """Updates the selected flag. The base currency always stays selected."""
    code = code.lower()
    if code == base_currency:
        return
    with closing(get_db_connection()) as conn, conn:
        conn.execute(
            "UPDATE currencies SET selected = ? WHERE code = ?",
            (int(is_selected), code)
        )


def get_selected_currencies():
    """Returns only the currencies marked as selected, for the converter page."""
    with closing(get_db_connection()) as conn:
        return to_dicts(conn.execute(
            """
            SELECT code, name, rate, selected
            FROM currencies
            WHERE selected = 1 OR code = ?
            ORDER BY rate ASC
            """,
            (base_currency,)
        ))
