package io.github.sarathm1.networth.ledger

/** Equal Ownership Shares; the first owners take whatever doesn't divide evenly. */
fun splitEqually(memberIds: List<String>): Map<String, Int> =
    memberIds.withIndex().associate { (i, id) -> id to 100 / memberIds.size + if (i < 100 % memberIds.size) 1 else 0 }
