package com.goudurixx.myaiconverter.core

import java.text.DecimalFormatSymbols
import java.util.Locale

private const val SEPARATORS = ".,٫"
private const val MAX_DECIMALS = 2

fun formatAmount(value: Double, locale: Locale = Locale.getDefault()): String =
    String.format(locale, "%.${MAX_DECIMALS}f", value)

/** Keeps digits and one decimal separator (dot or comma), with at most two decimals. */
fun sanitizeAmount(text: String, locale: Locale = Locale.getDefault()): String {
    val index = text.indexOfFirst { it in SEPARATORS }
    if (index < 0) return text.filter { it.isDigit() }
    val whole = text.take(index).filter { it.isDigit() }
    val decimals = text.drop(index).filter { it.isDigit() }.take(MAX_DECIMALS)
    return whole + DecimalFormatSymbols.getInstance(locale).decimalSeparator + decimals
}

/** Reads what the user typed, with a dot or a comma as decimal separator. */
fun parseAmount(text: String): Double? =
    text.map { if (it in SEPARATORS) '.' else it.digitToIntOrNull()?.digitToChar() ?: it }
        .joinToString("")
        .toDoubleOrNull()

/** True if [text] already represents [value], so it does not need reformatting. */
fun showsAmount(text: String, value: Double?): Boolean {
    if (value == null) return (parseAmount(text) ?: 0.0) == 0.0
    return parseAmount(text)?.let { formatAmount(it) == formatAmount(value) } ?: false
}
