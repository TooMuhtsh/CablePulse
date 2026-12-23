package io.github.toomuhtsh.cablepulse

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// Suivi d'une charge complète : des relevés réguliers, puis un bilan (énergie
// reçue, puissance maximale, moment où la charge ralentit). Aucun appel au
// système ici : tout se teste sur la JVM.

/** Un relevé pendant le suivi. */
data class ChargePoint(
    /** Temps écoulé depuis le début du suivi. */
    val elapsedMs: Long,
    val levelPercent: Int?,
    /** Puissance entrant dans la batterie, en milliwatts (négative si elle se vide). */
    val powerMw: Int?,
    val temperatureC: Double?,
)

/** Une charge suivie, en cours ou terminée. */
data class ChargeSession(
    /** Heure de début, qui sert aussi d'identifiant. */
    val startMs: Long,
    val charger: String?,
    val cable: String?,
    /** Puissance imprimée sur le chargeur, saisie par l'utilisateur. */
    val announcedWatts: Int?,
    val points: List<ChargePoint>,
) {
    val durationMs: Long get() = points.lastOrNull()?.elapsedMs ?: 0
    val title: String get() = listOfNotNull(charger, cable).joinToString(" · ").ifEmpty { "Charge suivie" }
}

data class ChargeSummary(
    val fromPercent: Int?,
    val toPercent: Int?,
    val durationMs: Long,
    /** Énergie entrée dans la batterie. */
    val energyWh: Double?,
    val peakWatts: Double?,
    val averageWatts: Double?,
    val maxTemperatureC: Double?,
    /** Niveau de batterie à partir duquel la charge ralentit pour de bon. */
    val slowdownPercent: Int?,
)

/** Au-delà de cet écart entre deux relevés, le téléphone dormait : on ne devine pas l'énergie. */
private const val MAX_GAP_MS = 120_000L

fun powerMw(currentUa: Long?, voltageMv: Int?): Int? =
    if (currentUa == null || voltageMv == null) null else (currentUa * voltageMv / 1_000_000).toInt()

fun summarize(session: ChargeSession): ChargeSummary {
    val points = session.points
    val smooth = smoothedPower(points)
    var energyMwMs = 0.0
    var coveredMs = 0L
    points.zipWithNext { a, b ->
        val gap = b.elapsedMs - a.elapsedMs
        if (gap in 1..MAX_GAP_MS && a.powerMw != null && b.powerMw != null) {
            energyMwMs += (a.powerMw + b.powerMw) / 2.0 * gap
            coveredMs += gap
        }
    }
    return ChargeSummary(
        fromPercent = points.firstNotNullOfOrNull { it.levelPercent },
        toPercent = points.asReversed().firstNotNullOfOrNull { it.levelPercent },
        durationMs = session.durationMs,
        energyWh = if (coveredMs > 0) energyMwMs / 3_600_000_000.0 else null,
        peakWatts = smooth.filterNotNull().maxOrNull()?.takeIf { it > 0 }?.let { it / 1000.0 },
        averageWatts = if (coveredMs > 0) energyMwMs / coveredMs / 1000.0 else null,
        maxTemperatureC = points.mapNotNull { it.temperatureC }.maxOrNull(),
        slowdownPercent = slowdown(points, smooth),
    )
}

/** Médiane glissante sur 5 relevés : un pic isolé n'est pas une puissance tenue. */
private fun smoothedPower(points: List<ChargePoint>): List<Int?> = points.indices.map { i ->
    val window = points.subList((i - 2).coerceAtLeast(0), (i + 3).coerceAtMost(points.size)).mapNotNull { it.powerMw }
    window.sorted().getOrNull(window.size / 2)
}

/** Relevés à tracer : lissés comme le maximum affiché, pour que la courbe et les chiffres concordent. */
internal fun curvePoints(points: List<ChargePoint>): List<ChargePoint> =
    smoothedPower(points).mapIndexed { i, power -> points[i].copy(powerMw = power) }

/**
 * Niveau où la puissance passe sous la moitié du maximum sans y revenir. Rien
 * si la charge n'a pas été suivie assez loin pour le dire (5 relevés après).
 */
private fun slowdown(points: List<ChargePoint>, smooth: List<Int?>): Int? {
    val peak = smooth.filterNotNull().maxOrNull()?.takeIf { it > 0 } ?: return null
    val lastFast = smooth.indexOfLast { it != null && it >= peak / 2 }
    if (points.size - lastFast <= 5) return null
    return points.drop(lastFast + 1).firstNotNullOfOrNull { it.levelPercent }
}

/** Garde au plus `max` relevés, répartis dans le temps, dont le premier et le dernier. */
fun thin(points: List<ChargePoint>, max: Int): List<ChargePoint> {
    if (points.size <= max || max < 2) return points
    return (0 until max).map { i -> points[(i.toLong() * (points.size - 1) / (max - 1)).toInt()] }
}

/** Le bilan en lignes, comme le détail d'une mesure. */
fun summaryFacts(session: ChargeSession, s: ChargeSummary = summarize(session)): List<Pair<String, String>> = buildList {
    if (s.fromPercent != null && s.toPercent != null) add("Batterie" to "${s.fromPercent}\u00A0% à ${s.toPercent}\u00A0%")
    add("Durée" to formatDuration(s.durationMs))
    session.announcedWatts?.let { add("Annoncé par le chargeur" to "$it\u00A0W") }
    s.peakWatts?.let { add("Puissance maximale reçue" to "≈ ${formatWatts(it)}") }
    s.averageWatts?.takeIf { it > 0 }?.let { add("Puissance moyenne reçue" to "≈ ${formatWatts(it)}") }
    s.energyWh?.takeIf { it > 0 }?.let { add("Énergie reçue" to String.format(Locale.FRANCE, "≈ %.1f\u00A0Wh", it)) }
    s.slowdownPercent?.let { add("La charge ralentit à" to "$it\u00A0%") }
    s.maxTemperatureC?.let { add("Température maximale" to String.format(Locale.FRANCE, "%.1f\u00A0°C", it)) }
}

/**
 * Ce que la batterie reçoit face à ce qu'annonce le chargeur. L'écart ne
 * condamne pas le chargeur : le téléphone choisit aussi sa puissance.
 */
fun announcedComparison(announcedWatts: Int?, receivedWatts: Double?): String? {
    if (announcedWatts == null || announcedWatts <= 0 || receivedWatts == null || receivedWatts <= 0) return null
    val percent = (receivedWatts * 100 / announcedWatts).toInt()
    val start = "Le chargeur annonce $announcedWatts\u00A0W, la batterie en reçoit ≈ ${formatWatts(receivedWatts)} ($percent\u00A0%)."
    return if (percent >= 70) {
        "$start L'écart est normal, une partie se perd ou sert à faire tourner le téléphone."
    } else {
        "$start La limite peut venir du téléphone, qui n'accepte pas toujours cette puissance, du câble ou du " +
            "chargeur. Essayez un autre câble, puis un autre chargeur, pour les départager."
    }
}

fun formatDuration(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return if (minutes < 60) "$minutes\u00A0min" else String.format(Locale.FRANCE, "%d\u00A0h %02d", minutes / 60, minutes % 60)
}

fun sessionsToJson(sessions: List<ChargeSession>): String = JSONArray(
    sessions.map { s ->
        JSONObject()
            .put("start_ms", s.startMs)
            .put("charger", s.charger ?: JSONObject.NULL)
            .put("cable", s.cable ?: JSONObject.NULL)
            .put("announced_w", s.announcedWatts ?: JSONObject.NULL)
            .put(
                "points",
                JSONArray(
                    s.points.map { p ->
                        JSONArray()
                            .put(p.elapsedMs)
                            .put(p.levelPercent ?: JSONObject.NULL)
                            .put(p.powerMw ?: JSONObject.NULL)
                            .put(p.temperatureC ?: JSONObject.NULL)
                    },
                ),
            )
    },
).toString()

fun sessionsFromJson(json: String?): List<ChargeSession> {
    val array = runCatching { JSONArray(json ?: return emptyList()) }.getOrNull() ?: return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val o = array.optJSONObject(i) ?: return@mapNotNull null
        val points = o.optJSONArray("points") ?: return@mapNotNull null
        fun text(key: String) = if (o.isNull(key)) null else o.optString(key).takeIf { it.isNotBlank() }
        ChargeSession(
            startMs = o.optLong("start_ms"),
            charger = text("charger"),
            cable = text("cable"),
            announcedWatts = if (o.isNull("announced_w")) null else o.optInt("announced_w"),
            points = (0 until points.length()).mapNotNull { j ->
                points.optJSONArray(j)?.let { p ->
                    ChargePoint(
                        elapsedMs = p.optLong(0),
                        levelPercent = if (p.isNull(1)) null else p.optInt(1),
                        powerMw = if (p.isNull(2)) null else p.optInt(2),
                        temperatureC = if (p.isNull(3)) null else p.optDouble(3),
                    )
                }
            },
        )
    }
}
