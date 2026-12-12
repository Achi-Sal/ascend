package com.ascend.fitness.data.friends

import com.ascend.fitness.data.db.ProfileEntity
import com.ascend.fitness.domain.ExerciseCatalog
import com.ascend.fitness.domain.HunterProgress
import com.ascend.fitness.domain.HunterRank
import com.ascend.fitness.domain.Muscle
import com.ascend.fitness.domain.Tier
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.roundToInt

/** The public, shareable part of a hunter's profile. Contains no workout log. */
@Serializable
data class HunterSnapshot(
    val v: Int = 1,
    val hunterId: String,
    val name: String,
    val title: String,
    val level: Int,
    val totalXp: Long,
    val str: Int,
    val agi: Int,
    val vit: Int,
    val end: Int,
    val wil: Int,
    val muscleXp: Map<String, Int>,
    val weeklySets: Map<String, Double> = emptyMap(),
    val totalWorkouts: Int,
    val weekStreak: Int,
    val lastWorkoutAt: Long? = null,
    val updatedAt: Long,
    val topLifts: List<TopLift> = emptyList(),
) {
    val rank: HunterRank get() = HunterRank.forLevel(level)
    fun xpOf(m: Muscle): Double = (muscleXp[m.name] ?: 0).toDouble()
    fun tierOf(m: Muscle): Tier = Tier.forXp(xpOf(m))
    val stats: List<Pair<String, Int>>
        get() = listOf("STR" to str, "AGI" to agi, "VIT" to vit, "END" to end, "WIL" to wil)

    companion object {
        fun from(profile: ProfileEntity, p: HunterProgress, catalog: ExerciseCatalog, now: Long = System.currentTimeMillis()) =
            HunterSnapshot(
                hunterId = profile.hunterId,
                name = profile.name,
                title = p.title,
                level = p.level,
                totalXp = p.totalXp,
                str = p.stats.str, agi = p.stats.agi, vit = p.stats.vit, end = p.stats.end, wil = p.stats.wil,
                muscleXp = p.muscles.mapKeys { it.key.name }.mapValues { it.value.xp.roundToInt() },
                weeklySets = p.muscles.mapKeys { it.key.name }.mapValues { (it.value.weeklySets * 10).roundToInt() / 10.0 },
                totalWorkouts = p.totalWorkouts,
                weekStreak = p.weekStreak,
                lastWorkoutAt = p.lastWorkoutAt,
                updatedAt = now,
                topLifts = p.bestE1rm.entries.sortedByDescending { it.value }.take(5)
                    .mapNotNull { (id, v) -> catalog[id]?.let { TopLift(it.name, (v * 10).roundToInt() / 10.0) } },
            )
    }
}

@Serializable
data class TopLift(val name: String, val e1rmKg: Double)

/** Cloud server settings a guild shares. A Firebase web API key identifies a project; it is not a secret. */
@Serializable
data class CloudConfig(val apiKey: String, val appId: String, val projectId: String) {
    val isValid: Boolean get() = apiKey.isNotBlank() && appId.isNotBlank() && projectId.isNotBlank()
}

/** Compact text codes that survive chat apps: PREFIX + base64url(deflate(json)). */
object ShareCodes {
    const val CARD_PREFIX = "ASCEND-CARD1:"
    const val GUILD_PREFIX = "ASCEND-GUILD1:"
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encodeCard(s: HunterSnapshot): String = CARD_PREFIX + pack(json.encodeToString(HunterSnapshot.serializer(), s))
    fun decodeCard(text: String): HunterSnapshot? = extract(text, CARD_PREFIX)?.let {
        runCatching { json.decodeFromString(HunterSnapshot.serializer(), unpack(it)) }.getOrNull()
    }

    fun encodeGuild(c: CloudConfig): String = GUILD_PREFIX + pack(json.encodeToString(CloudConfig.serializer(), c))
    fun decodeGuild(text: String): CloudConfig? = extract(text, GUILD_PREFIX)?.let {
        runCatching { json.decodeFromString(CloudConfig.serializer(), unpack(it)) }.getOrNull()
    }

    private fun extract(text: String, prefix: String): String? {
        val i = text.indexOf(prefix)
        if (i < 0) return null
        return text.substring(i + prefix.length).takeWhile { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifEmpty { null }
    }

    private fun pack(s: String): String {
        val d = Deflater(Deflater.BEST_COMPRESSION)
        d.setInput(s.toByteArray(Charsets.UTF_8)); d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    private fun unpack(s: String): String {
        val bytes = Base64.getUrlDecoder().decode(s)
        val inf = Inflater()
        inf.setInput(bytes)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!inf.finished()) {
            val n = inf.inflate(buf)
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
            out.write(buf, 0, n)
        }
        inf.end()
        return out.toString(Charsets.UTF_8.name())
    }
}
