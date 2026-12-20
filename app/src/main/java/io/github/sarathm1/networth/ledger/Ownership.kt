package io.github.sarathm1.networth.ledger

/** Equal Ownership Shares; the first owners take whatever doesn't divide evenly. */
fun splitEqually(memberIds: List<String>): Map<String, Int> =
    memberIds.withIndex().associate { (i, id) -> id to 100 / memberIds.size + if (i < 100 % memberIds.size) 1 else 0 }

private const val STEP = 5

/**
 * Moves 5% to or from one owner of a Joint Account. It comes from the largest other share, or goes to the
 * smallest, so the total stays 100. Nothing changes if that would leave an owner with less than 5%.
 */
fun stepShare(shares: Map<String, Int>, memberId: String, direction: Direction): Map<String, Int> {
    val others = (shares - memberId).entries
    val other = (if (direction == Direction.Up) others.maxByOrNull { it.value } else others.minByOrNull { it.value }) ?: return shares
    val change = if (direction == Direction.Up) STEP else -STEP
    val stepped = shares + (memberId to shares.getValue(memberId) + change) + (other.key to other.value - change)
    return if (stepped.values.any { it < STEP }) shares else stepped
}
