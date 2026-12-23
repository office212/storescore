package java.time.zone

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class ZoneOffsetTransition(val instant: Instant, val offsetBefore: ZoneOffset, val offsetAfter: ZoneOffset) {
    val isGap: Boolean get() = offsetAfter.totalSeconds > offsetBefore.totalSeconds
    val isOverlap: Boolean get() = !isGap
}

/** Found by asking the browser for the offset at moments around the one in question. No zone changes its clock twice within two days. */
class ZoneRules(private val zone: ZoneId) {
    fun getOffset(t: Instant): ZoneOffset = ZoneOffset.ofTotalSeconds(zone.offset(t.epochSecond))
    fun getValidOffsets(t: LocalDateTime): List<ZoneOffset> {
        val s = t.epochSecond(); val a = zone.offset(s - DAY); val b = zone.offset(s + DAY)
        if (a == b) return listOf(ZoneOffset.ofTotalSeconds(a))
        return listOf(a, b).filter { zone.offset(s - it) == it }.map(ZoneOffset::ofTotalSeconds)
    }
    /** The change of the clock that skips or repeats this local time, or null for an ordinary one. */
    fun getTransition(t: LocalDateTime): ZoneOffsetTransition? {
        if (getValidOffsets(t).size == 1) return null
        val s = t.epochSecond(); var lo = s - DAY; var hi = s + DAY; val a = zone.offset(lo); val b = zone.offset(hi)
        while (hi - lo > 1) { val mid = (lo + hi).floorDiv(2L); if (zone.offset(mid) == a) lo = mid else hi = mid }
        return ZoneOffsetTransition(Instant.ofEpochSecond(hi), ZoneOffset.ofTotalSeconds(a), ZoneOffset.ofTotalSeconds(b))
    }
    private companion object { const val DAY = 86400L }
}
