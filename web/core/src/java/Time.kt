@file:Suppress("unused")
package java.time

import com.storescore.web.js.offsetHere
import com.storescore.web.js.offsetOf
import com.storescore.web.js.zoneName

// The part of java.time that the shared sources use, with the same answers. The zones themselves come from the browser.

private const val DAY = 86400L
private const val NANOS = 1_000_000_000L

enum class DayOfWeek {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;
    val value: Int get() = ordinal + 1
    fun plus(days: Long): DayOfWeek = entries[(ordinal + days).mod(7L).toInt()]
    fun minus(days: Long): DayOfWeek = plus(-days)
    fun getDisplayName(style: java.time.format.TextStyle, locale: java.util.Locale): String =
        com.storescore.web.js.dateText(locale.toLanguageTag(), "{\"weekday\":\"${style.width}\"}", (4L + ordinal) * DAY * 1000.0)
    companion object { fun of(n: Int) = entries[n - 1] }
}

class Duration private constructor(val seconds: Long, val nano: Int) : Comparable<Duration> {
    fun toMillis(): Long = seconds * 1000 + nano / 1_000_000
    fun toSeconds(): Long = seconds
    fun toMinutes(): Long = seconds.floorDiv(60L).let { if (seconds < 0 && seconds % 60 != 0L) it + 1 else it }
    fun toHours(): Long = seconds / 3600
    fun toDays(): Long = seconds / DAY
    fun toNanos(): Long = seconds * NANOS + nano
    fun abs() = if (isNegative) make(-seconds, -nano.toLong()) else this
    fun negated() = make(-seconds, -nano.toLong())
    fun plusSeconds(s: Long) = Duration(seconds + s, nano)
    fun minusSeconds(s: Long) = Duration(seconds - s, nano)
    val isNegative: Boolean get() = seconds < 0
    val isZero: Boolean get() = seconds == 0L && nano == 0
    operator fun plus(o: Duration) = make(seconds + o.seconds, nano.toLong() + o.nano)
    operator fun minus(o: Duration) = make(seconds - o.seconds, nano.toLong() - o.nano)
    override fun compareTo(other: Duration) = compareValuesBy(this, other, { it.seconds }, { it.nano })
    override fun equals(other: Any?) = other is Duration && compareTo(other) == 0
    override fun hashCode() = seconds.hashCode() * 31 + nano
    override fun toString() = "PT${seconds}.${nano.toString().padStart(9, '0')}S"
    companion object {
        internal fun make(s: Long, n: Long) = Duration(s + n.floorDiv(NANOS), n.mod(NANOS).toInt())
        val ZERO = Duration(0, 0)
        fun ofSeconds(s: Long) = Duration(s, 0)
        fun ofMinutes(m: Long) = Duration(m * 60, 0)
        fun ofHours(h: Long) = Duration(h * 3600, 0)
        fun ofDays(d: Long) = Duration(d * DAY, 0)
        fun ofMillis(ms: Long) = make(ms.floorDiv(1000L), ms.mod(1000L) * 1_000_000)
        fun ofNanos(n: Long) = make(0, n)
        fun between(a: Instant, b: Instant) = make(b.epochSecond - a.epochSecond, b.nano.toLong() - a.nano)
    }
}

class Instant private constructor(val epochSecond: Long, val nano: Int) : Comparable<Instant> {
    fun plusNanos(n: Long) = make(epochSecond + n / NANOS, nano + n % NANOS)
    fun minusNanos(n: Long) = plusNanos(-n)
    fun plusMillis(ms: Long) = make(epochSecond + ms / 1000, nano + ms % 1000 * 1_000_000)
    fun minusMillis(ms: Long) = plusMillis(-ms)
    fun plusSeconds(s: Long) = Instant(epochSecond + s, nano)
    fun minusSeconds(s: Long) = Instant(epochSecond - s, nano)
    operator fun plus(d: Duration) = make(epochSecond + d.seconds, nano.toLong() + d.nano)
    operator fun minus(d: Duration) = make(epochSecond - d.seconds, nano.toLong() - d.nano)
    fun toEpochMilli(): Long = epochSecond * 1000 + nano / 1_000_000
    fun isBefore(o: Instant) = this < o
    fun isAfter(o: Instant) = this > o
    fun atZone(z: ZoneId) = ZonedDateTime(LocalDateTime.ofEpochSecond(epochSecond + z.offset(epochSecond), nano), z, z.offset(epochSecond))
    override fun compareTo(other: Instant) = compareValuesBy(this, other, { it.epochSecond }, { it.nano })
    override fun equals(other: Any?) = other is Instant && other.epochSecond == epochSecond && other.nano == nano
    override fun hashCode() = epochSecond.hashCode() + 51 * nano
    override fun toString(): String {
        val t = LocalDateTime.ofEpochSecond(epochSecond, nano); val time = t.time
        return "${t.date}T${two(time.hour)}:${two(time.minute)}:${two(time.second)}${fraction(nano)}Z"
    }
    companion object {
        private fun make(s: Long, n: Long) = Instant(s + n.floorDiv(NANOS), n.mod(NANOS).toInt())
        val EPOCH = Instant(0, 0)
        val MIN = Instant(-31557014167219200L, 0); val MAX = Instant(31556889864403199L, 999_999_999)
        fun now() = ofEpochMilli(com.storescore.web.js.now().toLong())
        fun ofEpochMilli(ms: Long) = make(ms.floorDiv(1000L), ms.mod(1000L) * 1_000_000)
        fun ofEpochSecond(s: Long, n: Long = 0) = make(s, n)
        fun parse(text: String): Instant {
            if (!text.endsWith("Z")) throw DateTimeException("not an instant: $text")
            val t = LocalDateTime.parse(text.dropLast(1)); return Instant(t.epochSecond(), t.time.nano)
        }
    }
}

open class DateTimeException(message: String) : RuntimeException(message)

class LocalDate private constructor(val year: Int, val monthValue: Int, val dayOfMonth: Int) : Comparable<LocalDate> {
    val month: Month get() = Month.entries[monthValue - 1]
    val dayOfWeek: DayOfWeek get() = DayOfWeek.entries[(toEpochDay() + 3).mod(7L).toInt()]
    fun toEpochDay(): Long {
        // Days since a 1 March, so that the leap day comes last (Howard Hinnant's algorithm).
        val y = (if (monthValue <= 2) year - 1 else year).toLong(); val era = y.floorDiv(400L); val yoe = y - era * 400
        val doy = (153 * (monthValue + (if (monthValue > 2) -3 else 9)) + 2) / 5 + dayOfMonth - 1
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
    }
    fun plusDays(d: Long) = ofEpochDay(toEpochDay() + d)
    fun minusDays(d: Long) = plusDays(-d)
    fun plusWeeks(w: Long) = plusDays(7 * w)
    fun plusMonths(m: Long): LocalDate { val n = year * 12L + monthValue - 1 + m; val y = n.floorDiv(12L).toInt(); val k = n.mod(12L).toInt() + 1; return LocalDate(y, k, minOf(dayOfMonth, length(y, k))) }
    fun withDayOfMonth(d: Int) = of(year, monthValue, d)
    fun lengthOfMonth() = length(year, monthValue)
    fun atTime(t: LocalTime) = LocalDateTime(this, t)
    fun atStartOfDay() = LocalDateTime(this, LocalTime.MIN)
    fun atStartOfDay(z: ZoneId) = LocalDateTime(this, LocalTime.MIDNIGHT).atZone(z)
    fun with(a: java.time.temporal.TemporalAdjuster): LocalDate = a.adjust(this)
    fun isBefore(o: LocalDate) = this < o
    fun isAfter(o: LocalDate) = this > o
    override fun compareTo(other: LocalDate) = compareValuesBy(this, other, { it.year }, { it.monthValue }, { it.dayOfMonth })
    override fun equals(other: Any?) = other is LocalDate && compareTo(other) == 0
    override fun hashCode() = (year and -0x800) xor ((year shl 11) + (monthValue shl 6) + dayOfMonth)
    override fun toString() = "${year.toString().padStart(4, '0')}-${two(monthValue)}-${two(dayOfMonth)}"
    companion object {
        private fun length(y: Int, m: Int) = when (m) { 2 -> if (y % 4 == 0 && (y % 100 != 0 || y % 400 == 0)) 29 else 28; 4, 6, 9, 11 -> 30; else -> 31 }
        val MIN = LocalDate(-999999999, 1, 1); val MAX = LocalDate(999999999, 12, 31)
        fun of(y: Int, m: Int, d: Int): LocalDate { if (m !in 1..12 || d !in 1..length(y, m)) throw DateTimeException("no such date: $y-$m-$d"); return LocalDate(y, m, d) }
        fun ofEpochDay(day: Long): LocalDate {
            val z = day + 719468; val era = z.floorDiv(146097L); val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365; val doy = doe - (365 * yoe + yoe / 4 - yoe / 100); val mp = (5 * doy + 2) / 153
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            return LocalDate((yoe + era * 400 + (if (m <= 2) 1 else 0)).toInt(), m, (doy - (153 * mp + 2) / 5 + 1).toInt())
        }
        fun now(z: ZoneId = ZoneId.systemDefault()) = Instant.now().atZone(z).toLocalDate()
        fun now(c: Clock) = c.instant().atZone(c.zone).toLocalDate()
        fun parse(text: String): LocalDate { val p = Regex("(-?\\d{4,9})-(\\d\\d)-(\\d\\d)").matchEntire(text) ?: throw DateTimeException("not a date: $text"); return of(p.groupValues[1].toInt(), p.groupValues[2].toInt(), p.groupValues[3].toInt()) }
    }
}

enum class Month {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;
    val value: Int get() = ordinal + 1
}

class LocalTime private constructor(private val nanos: Long) : Comparable<LocalTime> {
    val hour: Int get() = (nanos / (3600 * NANOS)).toInt()
    val minute: Int get() = (nanos / (60 * NANOS) % 60).toInt()
    val second: Int get() = (nanos / NANOS % 60).toInt()
    val nano: Int get() = (nanos % NANOS).toInt()
    fun toSecondOfDay(): Int = (nanos / NANOS).toInt()
    fun toNanoOfDay(): Long = nanos
    fun plusMinutes(m: Long) = LocalTime((nanos + (m % 1440) * 60 * NANOS).mod(DAY * NANOS))
    fun minusMinutes(m: Long) = plusMinutes(-m)
    fun plusHours(h: Long) = plusMinutes(h * 60)
    fun plusSeconds(s: Long) = LocalTime((nanos + (s % DAY) * NANOS).mod(DAY * NANOS))
    fun withSecond(s: Int) = of(hour, minute, s, nano)
    fun withNano(n: Int) = of(hour, minute, second, n)
    fun isBefore(o: LocalTime) = this < o
    fun isAfter(o: LocalTime) = this > o
    override fun compareTo(other: LocalTime) = nanos.compareTo(other.nanos)
    override fun equals(other: Any?) = other is LocalTime && other.nanos == nanos
    override fun hashCode() = nanos.hashCode()
    override fun toString() = "${two(hour)}:${two(minute)}" + (if (second > 0 || nano > 0) ":${two(second)}${fraction(nano)}" else "")
    companion object {
        val MIDNIGHT = LocalTime(0); val MIN = MIDNIGHT; val NOON = LocalTime(12 * 3600 * NANOS); val MAX = LocalTime(DAY * NANOS - 1)
        fun of(h: Int, m: Int, s: Int = 0, n: Int = 0): LocalTime { if (h !in 0..23 || m !in 0..59 || s !in 0..59) throw DateTimeException("no such time: $h:$m:$s"); return LocalTime((h * 3600L + m * 60 + s) * NANOS + n) }
        fun ofSecondOfDay(s: Long) = LocalTime(s * NANOS)
        fun ofNanoOfDay(n: Long) = LocalTime(n)
        fun now(z: ZoneId = ZoneId.systemDefault()) = Instant.now().atZone(z).toLocalTime()
        fun parse(text: String): LocalTime {
            val p = Regex("(\\d\\d):(\\d\\d)(?::(\\d\\d)(?:\\.(\\d{1,9}))?)?").matchEntire(text) ?: throw DateTimeException("not a time: $text"); val g = p.groupValues
            return of(g[1].toInt(), g[2].toInt(), g[3].ifEmpty { "0" }.toInt(), g[4].padEnd(9, '0').toInt())
        }
    }
}

class LocalDateTime internal constructor(internal val date: LocalDate, internal val time: LocalTime) : Comparable<LocalDateTime> {
    val year get() = date.year; val monthValue get() = date.monthValue; val dayOfMonth get() = date.dayOfMonth; val dayOfWeek get() = date.dayOfWeek
    val hour get() = time.hour; val minute get() = time.minute; val second get() = time.second
    fun toLocalDate() = date
    fun toLocalTime() = time
    internal fun epochSecond() = date.toEpochDay() * DAY + time.toSecondOfDay()
    fun plusSeconds(s: Long) = ofEpochSecond(epochSecond() + s, time.nano)
    fun toInstant(o: ZoneOffset): Instant = Instant.ofEpochSecond(epochSecond() - o.totalSeconds, time.nano.toLong())
    fun atZone(z: ZoneId): ZonedDateTime {
        val valid = z.rules.getValidOffsets(this)
        if (valid.isNotEmpty()) return ZonedDateTime(this, z, valid[0].totalSeconds)
        val t = z.rules.getTransition(this)!!
        return ZonedDateTime(plusSeconds((t.offsetAfter.totalSeconds - t.offsetBefore.totalSeconds).toLong()), z, t.offsetAfter.totalSeconds)
    }
    override fun compareTo(other: LocalDateTime) = compareValuesBy(this, other, { it.date }, { it.time })
    override fun equals(other: Any?) = other is LocalDateTime && other.date == date && other.time == time
    override fun hashCode() = date.hashCode() xor time.hashCode()
    override fun toString() = "${date}T$time"
    companion object {
        fun of(d: LocalDate, t: LocalTime) = LocalDateTime(d, t)
        internal fun ofEpochSecond(s: Long, nano: Int) = LocalDateTime(LocalDate.ofEpochDay(s.floorDiv(DAY)), LocalTime.ofNanoOfDay(s.mod(DAY) * NANOS + nano))
        fun parse(text: String) = LocalDateTime(LocalDate.parse(text.substringBefore('T')), LocalTime.parse(text.substringAfter('T', "")))
    }
}

class ZonedDateTime internal constructor(private val local: LocalDateTime, val zone: ZoneId, private val offsetSeconds: Int) {
    val year get() = local.year; val monthValue get() = local.monthValue; val dayOfMonth get() = local.dayOfMonth; val dayOfWeek get() = local.dayOfWeek
    val hour get() = local.hour; val minute get() = local.minute; val second get() = local.second
    val offset: ZoneOffset get() = ZoneOffset.ofTotalSeconds(offsetSeconds)
    fun toLocalDate() = local.date
    fun toLocalTime() = local.time
    fun toLocalDateTime() = local
    fun toInstant(): Instant = local.toInstant(offset)
    fun withEarlierOffsetAtOverlap(): ZonedDateTime = zone.rules.getValidOffsets(local).let { if (it.size > 1) ZonedDateTime(local, zone, it[0].totalSeconds) else this }
    fun plusDays(d: Long) = LocalDateTime(local.date.plusDays(d), local.time).atZone(zone)
    override fun toString() = "$local$offset[$zone]"
    companion object { fun now(c: Clock) = c.instant().atZone(c.zone) }
}

open class ZoneId internal constructor(val id: String) {
    /** Seconds east of Greenwich at a moment. */
    internal open fun offset(epochSecond: Long): Int = (if (id == here) offsetHere(epochSecond * 1000.0) else offsetOf(id, epochSecond * 1000.0)) * 60
    val rules: java.time.zone.ZoneRules get() = java.time.zone.ZoneRules(this)
    override fun equals(other: Any?) = other is ZoneId && other.id == id
    override fun hashCode() = id.hashCode()
    override fun toString() = id
    companion object {
        /** Asked anew each time the page is opened; a shop does not travel while it plays. */
        private val here = zoneName()
        fun systemDefault() = ZoneId(here)
        fun of(id: String): ZoneId = when {
            id == "Z" || id == "UTC" && here != "UTC" -> ZoneOffset.UTC.let { if (id == "Z") it else Fixed(id) }
            id == here -> ZoneId(id)
            offsetOf(id, 0.0) == -100000 -> throw DateTimeException("unknown zone $id")
            else -> ZoneId(id)
        }
    }
    private class Fixed(id: String) : ZoneId(id) { override fun offset(epochSecond: Long) = 0 }
}

class ZoneOffset private constructor(val totalSeconds: Int) : ZoneId(name(totalSeconds)) {
    override fun offset(epochSecond: Long) = totalSeconds
    companion object {
        val UTC = ZoneOffset(0)
        fun ofTotalSeconds(s: Int) = if (s == 0) UTC else ZoneOffset(s)
        fun ofHours(h: Int) = ofTotalSeconds(h * 3600)
        private fun name(s: Int): String { if (s == 0) return "Z"; val a = if (s < 0) -s else s; return (if (s < 0) "-" else "+") + two(a / 3600) + ":" + two(a / 60 % 60) }
    }
}

abstract class Clock {
    abstract val zone: ZoneId
    abstract fun instant(): Instant
    open fun millis() = instant().toEpochMilli()
    companion object {
        fun systemDefaultZone(): Clock = object : Clock() { override val zone get() = ZoneId.systemDefault(); override fun instant() = Instant.now() }
        fun systemUTC(): Clock = object : Clock() { override val zone get() = ZoneOffset.UTC; override fun instant() = Instant.now() }
        fun fixed(at: Instant, z: ZoneId): Clock = object : Clock() { override val zone get() = z; override fun instant() = at }
    }
}

internal fun two(n: Int) = n.toString().padStart(2, '0')
/** As Java prints it: nothing, or 3, 6 or 9 digits. */
internal fun fraction(nano: Int): String {
    if (nano == 0) return ""
    val t = nano.toString().padStart(9, '0')
    return "." + if (nano % 1_000_000 == 0) t.take(3) else if (nano % 1000 == 0) t.take(6) else t
}
