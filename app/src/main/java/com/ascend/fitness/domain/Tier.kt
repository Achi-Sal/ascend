package com.ascend.fitness.domain

/**
 * Rank tiers. A muscle's tier comes from its accumulated XP, where one hard
 * direct set = 10 XP (fractional set counting, Pelland et al. 2025). The
 * thresholds are spaced so that ~10–12 hard sets per muscle per week (the
 * evidence-based hypertrophy range) reaches C in ~2 months, A in ~7 months,
 * S in ~1 year and SS in ~1.5 years.
 */
enum class Tier(
    val label: String,
    val minXp: Int,
    val argb: Long,
    val title: String,
) {
    UNRANKED("—", 0, 0xFF1E293B, "Dormant"),
    E("E", 1, 0xFF94A3B8, "Awakened"),
    D("D", 240, 0xFF22C55E, "Initiate"),
    C("C", 720, 0xFF2563EB, "Adept"),
    B("B", 1600, 0xFFC084FC, "Elite"),
    A("A", 3200, 0xFFF59E0B, "Master"),
    S("S", 5600, 0xFFDC2626, "Sovereign"),
    SS("SS", 9000, 0xFFF9A8D4, "Transcendent");

    val next: Tier? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun forXp(xp: Double): Tier {
            if (xp <= 0.0) return UNRANKED
            return entries.last { xp >= it.minXp }
        }

        /** Progress in [0,1] from the current tier's floor to the next tier. */
        fun progressToNext(xp: Double): Float {
            val tier = forXp(xp)
            val next = tier.next ?: return 1f
            val floor = if (tier == UNRANKED) 0 else tier.minXp
            return ((xp - floor) / (next.minXp - floor)).toFloat().coerceIn(0f, 1f)
        }
    }
}

/** Overall hunter rank, derived from hunter level. */
enum class HunterRank(val label: String, val minLevel: Int, val argb: Long, val designation: String) {
    E("E", 1, 0xFF94A3B8, "E-Rank Hunter"),
    D("D", 10, 0xFF22C55E, "D-Rank Hunter"),
    C("C", 20, 0xFF2563EB, "C-Rank Hunter"),
    B("B", 30, 0xFFC084FC, "B-Rank Hunter"),
    A("A", 45, 0xFFF59E0B, "A-Rank Hunter"),
    S("S", 60, 0xFFDC2626, "S-Rank Hunter"),
    SS("SS", 80, 0xFFF9A8D4, "National-Level Hunter");

    companion object {
        fun forLevel(level: Int): HunterRank = entries.last { level >= it.minLevel }
    }
}
