package io.github.sarathm1.networth.ledger

/** Whether an Account adds to net worth or subtracts from it. */
enum class Side { Asset, Liability }

/** The kind of an Account, which also fixes its [side]. */
data class AccountType(val id: String, val name: String, val side: Side, val builtIn: Boolean)

/** Built-in types live in code, not the database. Their IDs are written to the Sheet: never change one. */
internal val BUILT_IN_TYPES = listOf(
    builtIn("savings", "Savings", Side.Asset),
    builtIn("fd", "Fixed Deposit", Side.Asset),
    builtIn("rd", "Recurring Deposit", Side.Asset),
    builtIn("mf", "Mutual Fund", Side.Asset),
    builtIn("stocks", "Stocks", Side.Asset),
    builtIn("ppf", "PPF", Side.Asset),
    builtIn("epf", "EPF", Side.Asset),
    builtIn("nps", "NPS", Side.Asset),
    builtIn("gold", "Gold", Side.Asset),
    builtIn("property", "Property", Side.Asset),
    builtIn("home-loan", "Home Loan", Side.Liability),
    builtIn("vehicle-loan", "Vehicle Loan", Side.Liability),
    builtIn("personal-loan", "Personal Loan", Side.Liability),
    builtIn("credit-card", "Credit Card", Side.Liability),
)

private fun builtIn(id: String, name: String, side: Side) = AccountType(id, name, side, builtIn = true)
