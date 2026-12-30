package com.nil.behisebe.utils

import kotlin.math.roundToInt
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val displayDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val dayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
private val weekdayFormatter = DateTimeFormatter.ofPattern("EEE")
private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

private val amountShape = Regex("""[0-9]*\.?[0-9]*""")
private const val MAX_WHOLE_DIGITS = 10
private const val MAX_DECIMALS = 2

fun String.toLocalDateOrNull(): LocalDate? =
    runCatching { LocalDate.parse(this, isoFormatter) }.getOrNull()

fun String.toDisplayDate(): String =
    toLocalDateOrNull()?.format(displayDateFormatter) ?: this

/** "Today", "Yesterday" or e.g. "Tue, 3 Mar" for an ISO date. */
fun String.toDayLabel(today: LocalDate): String {
    val date = toLocalDateOrNull() ?: return this
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(dayFormatter)
    }
}

/** The day of an instant in epoch milliseconds, in the device time zone. */
fun Long.toDisplayDate(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(displayDateFormatter)

/** Short weekday name, e.g. "Tue". */
fun LocalDate.toWeekdayLabel(): String = format(weekdayFormatter)

fun String.toDisplayMonth(): String =
    runCatching { YearMonth.parse(this).format(monthFormatter) }
        .getOrDefault(this)

fun LocalDate.toIso(): String = format(isoFormatter)

/** Material date pickers represent a day as midnight UTC, whatever the device time zone. */
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun Long.utcMillisToLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/**
 * Paise as rupees with Indian digit grouping, e.g. "₹ 1,23,456.00" or "−₹ 500.00". Grouped by hand,
 * so the result does not depend on the device language.
 */
fun Long.toCurrency(): String {
    val digits = toString().removePrefix("-").padStart(MAX_DECIMALS + 1, '0')
    val whole = digits.dropLast(MAX_DECIMALS)
    val pairs = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    val grouped = if (pairs.isEmpty()) whole else "$pairs,${whole.takeLast(3)}"
    val sign = if (this < 0) "\u2212" else ""
    return "$sign₹ $grouped.${digits.takeLast(MAX_DECIMALS)}"
}

/** Paise as plain rupees for editing, without trailing zeros. */
fun Long.toPlainAmount(): String =
    BigDecimal.valueOf(this, MAX_DECIMALS).stripTrailingZeros().toPlainString()

/** The typed rupees as paise if they can be saved: above zero and within the digit limits. */
fun String.toAmountMinorOrNull(): Long? =
    takeIf {
        amountShape.matches(it) &&
            it.wholeDigitCount <= MAX_WHOLE_DIGITS &&
            it.decimalCount <= MAX_DECIMALS
    }
        ?.toBigDecimalOrNull()
        ?.movePointRight(MAX_DECIMALS)
        ?.toLong()
        ?.takeIf { it > 0 }

private val String.wholeDigitCount: Int get() = substringBefore('.').length
private val String.decimalCount: Int get() = substringAfter('.', "").length

/**
 * Returns the amount text after an edit, or [current] if [input] is not an acceptable amount.
 * An existing value outside the rules can still be shortened, so that it can be corrected.
 */
fun sanitizeAmountInput(input: String, current: String): String {
    // A lone comma is the decimal separator on some keyboards; alongside a dot it groups digits.
    val text = if ('.' in input) input.replace(",", "") else input.replace(',', '.')
    if (!amountShape.matches(text)) {
        val isRemoval = text.length < current.length
        return if (isRemoval && !amountShape.matches(current)) text else current
    }
    val withinLimits =
        (text.wholeDigitCount <= MAX_WHOLE_DIGITS || text.wholeDigitCount < current.wholeDigitCount) &&
            text.decimalCount <= MAX_DECIMALS
    return if (withinLimits) text else current
}

/** A count with its noun, e.g. "1 expense" or "240 expenses". */
fun Int.withNoun(singular: String, plural: String = singular + "s"): String =
    "$this ${if (this == 1) singular else plural}"

/** Rounded percentage that never shows a real share as 0% or an incomplete one as 100%. */
fun Float.toPercentLabel(): String {
    val percent = (this * 100).roundToInt()
    return when {
        this > 0f && percent == 0 -> "<1%"
        this < 1f && percent == 100 -> ">99%"
        else -> "$percent%"
    }
}

/** This newest-first list of yyyy-MM with [current] added if it is missing. */
fun List<String>.withMonth(current: YearMonth): List<String> =
    if (current.toString() in this) this else (this + current.toString()).sortedDescending()

/** The month to show: [selected] while it is in this list, otherwise [current]. */
fun List<String>.activeMonth(selected: String, current: YearMonth): String =
    if (selected in this) selected else current.toString()

/**
 * What to remember when the user picks [month]. For the current month that is no selection at all,
 * so that the app moves on by itself when the next month begins.
 */
fun monthSelection(month: String, today: LocalDate): String =
    if (month == YearMonth.from(today).toString()) "" else month

/** Makes the text match itself in SQL LIKE ... ESCAPE '\'. */
fun String.escapeLike(): String =
    replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** An amount typed into search, with or without the ₹ and commas that the app displays. */
fun String.toSearchAmountOrNull(): Long? =
    removePrefix("₹").replace(",", "").trim().toAmountMinorOrNull()
