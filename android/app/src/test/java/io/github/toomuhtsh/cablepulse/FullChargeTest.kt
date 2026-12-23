package io.github.toomuhtsh.cablepulse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullChargeTest {
    private fun session(points: List<ChargePoint>, watts: Int? = 45) =
        ChargeSession(1_000, "Chargeur 45 W", "noir 2 m", watts, points)

    /** Une charge à 20 W jusqu'à 80 %, puis 5 W. Un relevé par minute, un point par minute. */
    private val typical = session(
        (0..60).map { i -> ChargePoint(i * 60_000L, 40 + i, if (40 + i < 80) 20_000 else 5_000, 30.0 + i / 10.0) },
    )

    @Test
    fun summaryOfATypicalCharge() {
        val s = summarize(typical)
        assertEquals(40, s.fromPercent)
        assertEquals(100, s.toPercent)
        assertEquals(3_600_000L, s.durationMs)
        assertEquals(20.0, s.peakWatts!!, 0.01)
        // 39 min à 20 W, 1 min de transition à 12,5 W, 20 min à 5 W.
        assertEquals((39 * 20 + 12.5 + 20 * 5) / 60, s.energyWh!!, 0.01)
        assertEquals(80, s.slowdownPercent)
        assertEquals(36.0, s.maxTemperatureC!!, 0.01)
        assertTrue(summaryFacts(typical).contains("Durée" to "1\u00A0h 00"))
    }

    @Test
    fun aSpikeIsNotThePeakAndASleepIsNotEnergy() {
        val spike = session((0..20).map { i -> ChargePoint(i * 10_000L, 50, if (i == 10) 90_000 else 10_000, null) })
        assertEquals(10.0, summarize(spike).peakWatts!!, 0.01)
        assertNull(summarize(spike).slowdownPercent)
        // Deux relevés séparés d'une heure : rien n'est supposé entre les deux.
        val gap = session(listOf(ChargePoint(0, 20, 10_000, null), ChargePoint(3_600_000, 60, 10_000, null)))
        assertNull(summarize(gap).energyWh)
    }

    @Test
    fun emptyOrUnknownReadingsDoNotCrash() {
        val nothing = summarize(session(emptyList()))
        assertNull(nothing.peakWatts)
        assertNull(nothing.energyWh)
        val unknown = summarize(session((0..9).map { ChargePoint(it * 10_000L, null, null, null) }))
        assertNull(unknown.peakWatts)
        assertNull(unknown.slowdownPercent)
        assertNull(powerMw(null, 4000))
        assertEquals(16_000, powerMw(4_000_000, 4000))
    }

    @Test
    fun curvePeaksAtTheDisplayedMaximum() {
        // Un pic isolé à 30 W ne doit apparaître ni dans la courbe ni dans le tableau.
        val points = (0..9).map { ChargePoint(it * 10_000L, 50, if (it == 5) 30_000 else 17_100, null) }
        assertEquals(17.1, summarize(session(points)).peakWatts!!, 0.001)
        assertEquals(17_100, curvePoints(points).maxOf { it.powerMw!! })
    }

    @Test
    fun announcedPowerIsCompared() {
        assertTrue(announcedComparison(45, 16.0)!!.contains("(35\u00A0%)"))
        assertTrue(announcedComparison(20, 16.0)!!.contains("L'écart est normal"))
        assertNull(announcedComparison(null, 16.0))
        assertNull(announcedComparison(45, null))
    }

    @Test
    fun roundTripAndThinning() {
        val sessions = listOf(
            typical,
            ChargeSession(5, null, null, null, listOf(ChargePoint(0, null, null, null), ChargePoint(10, 5, -200, 21.5))),
        )
        assertEquals(sessions, sessionsFromJson(sessionsToJson(sessions)))
        assertEquals(emptyList<ChargeSession>(), sessionsFromJson("pas du json"))
        val thinned = thin(typical.points, 10)
        assertEquals(10, thinned.size)
        assertEquals(typical.points.first(), thinned.first())
        assertEquals(typical.points.last(), thinned.last())
        assertEquals(typical.points, thin(typical.points, 61))
    }

    @Test
    fun durations() {
        assertEquals("0\u00A0min", formatDuration(59_000))
        assertEquals("59\u00A0min", formatDuration(3_599_000))
        assertEquals("2\u00A0h 05", formatDuration(7_500_000))
    }
}
