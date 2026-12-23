@file:Suppress("unused")
package java.time.temporal
import java.time.DayOfWeek
import java.time.LocalDate
fun interface TemporalAdjuster { fun adjust(d: LocalDate): LocalDate }
object TemporalAdjusters {
    fun previousOrSame(day: DayOfWeek) = TemporalAdjuster { d -> d.minusDays((d.dayOfWeek.ordinal - day.ordinal).mod(7).toLong()) }
    fun nextOrSame(day: DayOfWeek) = TemporalAdjuster { d -> d.plusDays((day.ordinal - d.dayOfWeek.ordinal).mod(7).toLong()) }
    fun next(day: DayOfWeek) = TemporalAdjuster { d -> d.plusDays(((day.ordinal - d.dayOfWeek.ordinal - 1).mod(7) + 1).toLong()) }
}
class WeekFields private constructor(val firstDayOfWeek: DayOfWeek) {
    companion object { fun of(l: java.util.Locale) = WeekFields(DayOfWeek.of(com.storescore.web.js.firstDay(l.toLanguageTag()))) }
}
