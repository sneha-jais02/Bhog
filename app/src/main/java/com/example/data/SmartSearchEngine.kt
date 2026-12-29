package com.example.data

import kotlin.math.min

/**
 * Spelling-tolerant & devotional-synonym smart search engine mirroring Section 6.3 of the Bhog proposal.
 * Examples:
 *  - "pooja", "puja", "poojan" all resolve to the same Pooja essentials.
 *  - "agarbathi" (typo) resolves to sandalwood agarbatti / incense.
 *  - "kapur" resolves to Bhimseni camphor.
 */
object SmartSearchEngine {
    private val synonymGroups: List<Set<String>> = listOf(
        setOf("pooja", "puja", "poojan", "pujan", "worship", "aarti", "arti", "thali"),
        setOf("agarbatti", "agarbathi", "agarbati", "incense", "dhoop", "dhup", "batti", "sticks"),
        setOf("diya", "deepak", "deep", "lamp", "oil", "vilakku", "diyas"),
        setOf("camphor", "kapoor", "kapur", "karpoor", "bhimseni"),
        setOf("marigold", "genda", "genda phool", "phool", "flower", "flowers", "pushp"),
        setOf("jasmine", "mogra", "gajra", "garland", "mala", "haar"),
        setOf("tulsi", "basil", "holy", "vrinda", "patta"),
        setOf("rose", "gulab", "petals", "pankhudi"),
        setOf("kumkum", "roli", "sindoor", "haldi", "turmeric", "tilak", "akshat"),
        setOf("prasad", "bhog", "sweet", "sweets", "ladoo", "laddu", "panchamrit"),
        setOf("brass", "kalash", "bell", "ghanti", "idol", "murti", "decor"),
    )

    fun search(products: List<Product>, rawQuery: String): List<Product> {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return products

        val queryTokens = query.split(Regex("\\s+")).filter { it.isNotBlank() }
        val expandedTokens = buildSet {
            for (token in queryTokens) {
                add(token)
                synonymGroups.filter { group -> group.any { it.contains(token) || similarity(it, token) >= 0.72 } }
                    .forEach { addAll(it) }
            }
        }

        val scored = products.mapNotNull { product ->
            val name = product.name.lowercase()
            val cat = product.categoryName.lowercase()
            val kw = product.keywords.lowercase()
            val desc = product.description.lowercase()
            val corpusTokens = "$name $cat $kw $desc"
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 2 }

            var score = 0.0
            if (name.contains(query)) score += 100.0
            else if (name.startsWith(query)) score += 110.0

            for (token in queryTokens) {
                if (name.contains(token)) score += 45.0
                if (cat.contains(token)) score += 24.0
                if (kw.contains(token)) score += 28.0
                val bestFuzzy = corpusTokens.maxOfOrNull { similarity(it, token) } ?: 0.0
                if (bestFuzzy >= 0.65) score += bestFuzzy * 32.0
            }

            for (syn in expandedTokens) {
                if (syn !in queryTokens) {
                    if (name.contains(syn)) score += 20.0
                    else if (kw.contains(syn) || cat.contains(syn)) score += 14.0
                }
            }

            if (score >= 12.0) product to score else null
        }

        return scored.sortedByDescending { it.second }.map { it.first }
    }

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1.0
        return 1.0 - (levenshtein(a, b).toDouble() / maxLen.toDouble())
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
            }
        }
        return dp[m][n]
    }
}
