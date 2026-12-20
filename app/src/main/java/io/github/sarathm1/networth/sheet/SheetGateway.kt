package io.github.sarathm1.networth.sheet

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** One cell, as a real value: the Sheet stores numbers and dates, and only formats them as text. */
sealed interface Cell {
    data object Empty : Cell
    data class Text(val text: String) : Cell
    data class Number(val number: Long) : Cell
    /** Whole rupees, shown with Indian grouping. */
    data class Rupees(val rupees: Long) : Cell
    /** Stored as the 1st of the month, shown as "Dec 2026". */
    data class Month(val month: YearMonth) : Cell
    data class Date(val date: LocalDate) : Cell
    data class Percent(val percent: Int) : Cell
    /** A number as the Sheet gives it back: dates are serial days and percentages are fractions. */
    data class Raw(val number: Double) : Cell
}

/** Sheets counts days from 30 December 1899. */
private val EPOCH = LocalDate.of(1899, 12, 30)
internal fun serial(date: LocalDate): Long = ChronoUnit.DAYS.between(EPOCH, date)
internal fun fromSerial(days: Double): LocalDate = EPOCH.plusDays(days.toLong())

/** One tab, rewritten in full on every push. */
data class Tab(
    val name: String,
    val rows: List<List<Cell>>,
    val frozenRows: Int = 1,
    val frozenColumns: Int = 0,
    val hidden: Boolean = false,
    /** The grid never shrinks below this, so a chart's fixed range keeps its size. */
    val minRows: Int = 0,
    /** Columns A (Month) and B (Net worth) below the header get one line chart, added once. */
    val netWorthChart: Boolean = false,
)

/** What Drive says about the Household's Sheet before a push. */
sealed interface SheetCheck {
    /** It's there; [meta] is its Meta tab, empty if it has none yet. */
    data class Found(val meta: Map<String, String>) : SheetCheck
    data object Trashed : SheetCheck
    /** Deleted for good, or no longer shared with the app. */
    data object Missing : SheetCheck
}

/** The Google Sheet, as the mirror sees it. The real one talks to Google; tests use an in-memory fake. */
interface SheetGateway {
    /** Makes a new, tagged Sheet in the owner's Drive and returns its ID. */
    suspend fun create(title: String): String

    /** Replaces every app-managed tab with [tabs], in this order, in one go. */
    suspend fun write(sheetId: String, tabs: List<Tab>)

    /** Whether the Sheet is still there, and what its Meta tab says. */
    suspend fun check(sheetId: String): SheetCheck

    /** The Sheet's name in Drive, which the owner may have changed. */
    suspend fun name(sheetId: String): String

    /** Takes the Sheet out of Drive's trash. */
    suspend fun untrash(sheetId: String)

    /** Tags a Sheet the owner picked as the Household's, so [find] finds it from now on. */
    suspend fun claim(sheetId: String)

    /** The newest Sheet this app created in the owner's Drive that isn't in the bin, if any. */
    suspend fun find(): String?

    /** Every tab's rows as stored: [Cell.Text], [Cell.Raw] or [Cell.Empty]. */
    suspend fun read(sheetId: String): Map<String, List<List<Cell>>>
}

/** Google wants the owner to sign in again before the app may reach the Sheet. */
class SignInNeeded : Exception("Sign in to Google again")
