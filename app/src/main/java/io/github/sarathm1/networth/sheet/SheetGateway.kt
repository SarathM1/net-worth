package io.github.sarathm1.networth.sheet

import java.time.LocalDate
import java.time.YearMonth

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
}

/** One tab, rewritten in full on every push. */
data class Tab(val name: String, val rows: List<List<Cell>>, val frozenRows: Int = 1, val frozenColumns: Int = 0, val hidden: Boolean = false)

/** The Google Sheet, as the mirror sees it. The real one talks to Google; tests use an in-memory fake. */
interface SheetGateway {
    /** Makes a new, tagged Sheet in the owner's Drive and returns its ID. */
    suspend fun create(title: String): String

    /** Replaces every app-managed tab with [tabs], in this order, in one go. */
    suspend fun write(sheetId: String, tabs: List<Tab>)
}

/** Google wants the owner to sign in again before the app may reach the Sheet. */
class SignInNeeded : Exception("Sign in to Google again")
