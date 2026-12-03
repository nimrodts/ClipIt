package com.nimroddayan.clipit.data

/** The SMS senders coupons are accepted from. Case and surrounding spaces don't matter. */
object TrustedSenders {
    private fun same(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    /** With no trusted senders, messages from everyone are checked. */
    fun allows(trusted: Set<String>, sender: String): Boolean = trusted.isEmpty() || trusted.any { same(it, sender) }

    fun add(trusted: Set<String>, sender: String): Set<String> =
            if (sender.isBlank() || trusted.any { same(it, sender) }) trusted else trusted + sender.trim()

    /** Removes every spelling of [sender]. */
    fun remove(trusted: Set<String>, sender: String): Set<String> = trusted.filterNot { same(it, sender) }.toSet()

    /** One row per sender, however many spellings were saved. */
    fun distinct(trusted: Set<String>): List<String> =
            trusted.sorted().distinctBy { it.trim().lowercase() }.sortedBy { it.lowercase() }
}
