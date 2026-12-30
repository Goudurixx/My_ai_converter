# My AI converter

[![CI](https://github.com/Goudurixx/My_ai_converter/actions/workflows/ci.yml/badge.svg)](https://github.com/Goudurixx/My_ai_converter/actions/workflows/ci.yml)

An Android currency converter written in Kotlin and Jetpack Compose, with its data layer in Python. The Python code runs inside the app through [Chaquopy](https://chaquo.com/chaquopy/).

<p align="center">
  <img src="docs/images/screens.png" alt="Four screens in French: the currency list, a search for us dollar, 10 euros converted to dollars, and 12,50 euros converted to dollars" width="900">
</p>
<p align="center"><em>From the emulator test, in French, with the rates of 30 December 2026.</em></p>

## Features

- Pick up to 5 currencies, euro included, from a searchable list of more than 300, crypto included.
- Type an amount in any of them and the others update as you type.
- Rates are cached on the device, so the app works offline after the first download. They are refreshed when the app starts if they are more than a day old.

## Build and run

You need:

- Android Studio, or the Android SDK (platform 36) with JDK 17 or later
- Python 3.14 on your `PATH`, which Chaquopy uses at build time
- A device or emulator with Android 10 (API 29) or later, `arm64-v8a` or `x86_64`

```bash
cd Converter
./gradlew installDebug
```

Every CI run also attaches a debug APK.

## Tests

```bash
cd Converter
./gradlew testDebugUnitTest          # amount parsing and formatting
pip install pytest requests
python -m pytest app/src/test/python # rates, cache and selection
```

## How it works

| Layer | Where | Role |
| --- | --- | --- |
| UI | `presentation/`, `MainActivity.kt` | Two swipeable Compose screens (converter and currency list) and their view models |
| Domain | `domain/` | Models, use cases and the `CurrencyRepository` interface |
| Data | `data/` | `CurrencyRepositoryImpl`, which calls the Python modules |
| Python | `app/src/main/python/` | Downloads the rates, stores them in SQLite, and provides symbols and flags |

Dependencies are injected with Hilt. All rates are stored against the euro, set by `DEFAULT_CURRENCY` in `core/GlobalConstraint.kt`.

Rates come from [fawazahmed0/exchange-api](https://github.com/fawazahmed0/exchange-api), a free API updated daily.

## Limitations

- Flags are built from the first two letters of the currency code, so they are wrong for most cryptocurrencies.
- Amounts show two decimals, so very small values appear as `0.00`.
- If the very first download fails, the list stays empty until the app is restarted.
- Despite the name, there is no AI in the app.
