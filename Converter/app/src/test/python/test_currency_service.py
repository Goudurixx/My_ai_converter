import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "main" / "python"))

import code_symbols_service  # noqa: E402
import currency_service as service  # noqa: E402

NAMES = {"eur": "Euro", "usd": "US Dollar", "pln": "Polish Zloty", "old": "No rate", "xyz": ""}


@pytest.fixture
def api(tmp_path, monkeypatch):
    rates = {"eur": 1, "usd": 1.1, "pln": 4.2}
    monkeypatch.setattr(service, "DB_PATH", str(tmp_path / "test.db"))
    monkeypatch.setattr(
        service, "fetch_json",
        lambda path: NAMES if path == "currencies.json" else {"eur": rates}
    )
    service.initialize("eur")
    return rates


def by_code(currencies):
    return {c["code"]: c for c in currencies}


def test_first_sync(api):
    assert service.needs_sync()
    assert service.populate_database() == 4
    assert not service.needs_sync()
    currencies = by_code(service.get_filtered_currencies())
    assert currencies["usd"]["rate"] == 1.1
    assert currencies["old"]["rate"] is None
    assert [c["code"] for c in service.get_selected_currencies()] == ["eur"]


def test_old_rates_are_refreshed_and_selection_kept(api, monkeypatch):
    service.populate_database()
    service.toggle_currency_selection("usd", True)
    api["usd"] = 1.2
    now = service.time.time()
    monkeypatch.setattr(service.time, "time", lambda: now + service.MAX_AGE_SECONDS)
    assert service.needs_sync()
    service.populate_database()
    usd = by_code(service.get_selected_currencies())["usd"]
    assert (usd["rate"], usd["selected"]) == (1.2, 1)


def test_failed_sync_keeps_cached_rates(api, monkeypatch):
    service.populate_database()

    def offline(path):
        raise OSError("offline")

    monkeypatch.setattr(service, "fetch_json", offline)
    assert service.populate_database() == 0
    assert by_code(service.get_filtered_currencies())["usd"]["rate"] == 1.1


def test_filter_matches_code_and_name(api):
    service.populate_database()
    assert set(by_code(service.get_filtered_currencies("zlo"))) == {"eur", "pln"}
    assert set(by_code(service.get_filtered_currencies("USD"))) == {"eur", "usd"}


def test_base_currency_stays_selected(api):
    service.populate_database()
    service.toggle_currency_selection("EUR", False)
    assert by_code(service.get_selected_currencies())["eur"]["selected"] == 1


def test_symbols():
    assert all(code_symbols_service.currency_symbols.values())
    assert code_symbols_service.get_symbols_from_code("EUR") == "€"
    assert code_symbols_service.get_symbols_from_code("DOGE") == "DOGE"
