package com.storescore.engine.catalog

import com.storescore.engine.catalog.BusinessType.*
import com.storescore.engine.model.L10n
import java.time.DayOfWeek

/** From [startMinute] (minutes after local midnight) this preset plays until the next slot or closing. */
data class TemplateSlot(val startMinute: Int, val presetId: String)

/** Which days a shop opens. A short day ends at [shortClose] at the latest. */
enum class WeekTemplate(val title: L10n, private val short: Set<DayOfWeek>, private val closed: Set<DayOfWeek>) {
    ISRAEL(L10n("Friday short, Saturday closed", "שישי קצר, שבת סגור"), setOf(DayOfWeek.FRIDAY), setOf(DayOfWeek.SATURDAY)),
    SUNDAY_CLOSED(L10n("Sunday closed", "יום ראשון סגור"), emptySet(), setOf(DayOfWeek.SUNDAY)),
    EVERY_DAY(L10n("Open every day", "פתוח כל יום"), emptySet(), emptySet()),
    ;

    /** When [day] ends for a shop following [template], or null if it stays closed. */
    fun closingMinute(day: DayOfWeek, template: DayTemplate): Int? = when (day) {
        in closed -> null
        // A place that opens in the afternoon has no short Friday to speak of.
        in short -> if (template.slots.first().startMinute + 60 <= shortClose) minOf(template.closingMinute, shortClose) else null
        else -> template.closingMinute
    }

    companion object { const val shortClose = 14 * 60 + 30 }
}

/** A ready day the owner can take as is or edit. [closingMinute] above 1440 means after midnight. */
data class DayTemplate(
    val id: String,
    val name: L10n,
    val businessType: BusinessType,
    val slots: List<TemplateSlot>,
    val closingMinute: Int,
    val week: WeekTemplate,
)

object DayTemplates {
    val all: List<DayTemplate>

    fun forBusiness(type: BusinessType): List<DayTemplate> = all.filter { it.businessType == type }

    private fun minute(clock: String): Int = clock.substringBefore(':').toInt() * 60 + clock.substringAfter(':').toInt()

    init {
        val out = ArrayList<DayTemplate>()
        fun day(id: String, type: BusinessType, en: String, he: String, closing: String, vararg slots: Pair<String, String>, week: WeekTemplate = WeekTemplate.ISRAEL) {
            out += DayTemplate(id, L10n(en, he), type, slots.map { (t, preset) -> TemplateSlot(minute(t), preset) }, minute(closing), week)
        }
        day("cafe-classic", CAFE, "Classic cafe day", "יום קלאסי בבית קפה", "20:00", "07:00" to "morning-cafe", "11:00" to "bistro-lunch", "14:30" to "lofi-afternoon", "17:30" to "soft-jazz")
        day("cafe-acoustic", CAFE, "Acoustic day", "יום אקוסטי", "19:00", "07:30" to "fresh-bread", "11:30" to "folk-shelf", "16:00" to "around-the-world")
        day("cafe-late", CAFE, "Open late", "פתוח עד מאוחר", "23:00", "08:00" to "morning-cafe", "12:00" to "mediterranean-sun", "16:00" to "lofi-afternoon", "19:30" to "paris-table", "21:30" to "soft-jazz", week = WeekTemplate.EVERY_DAY)

        day("restaurant-lunch-dinner", RESTAURANT, "Lunch to dinner", "מצהריים עד ערב", "23:00", "11:30" to "bistro-lunch", "15:30" to "soft-jazz", "18:30" to "mediterranean-sun", "21:00" to "candle-dinner", week = WeekTemplate.EVERY_DAY)
        day("restaurant-italian", RESTAURANT, "Italian evening", "ערב איטלקי", "23:30", "12:00" to "italian-table", "16:00" to "lobby-piano", "19:00" to "italian-table", "21:30" to "candle-dinner", week = WeekTemplate.SUNDAY_CLOSED)
        day("restaurant-lively", RESTAURANT, "Lively kitchen", "מטבח תוסס", "24:00", "12:00" to "bistro-lunch", "17:00" to "tapas-night", "20:00" to "latin-evening", "22:30" to "rooftop-sunset", week = WeekTemplate.EVERY_DAY)

        day("bakery-early", BAKERY, "Early birds", "משכימי קום", "18:00", "06:00" to "morning-cafe", "09:00" to "fresh-bread", "14:00" to "easy-shopping")
        day("bakery-shabbat", BAKERY, "Before Shabbat", "לקראת שבת", "16:00", "06:00" to "fresh-bread", "10:00" to "hasidic-warmth", "13:00" to "towards-shabbat")

        day("winebar-evening", WINE_BAR, "Slow evening", "ערב איטי", "25:00", "18:00" to "soft-jazz", "20:00" to "wine-hour", "23:00" to "night-lounge", week = WeekTemplate.EVERY_DAY)
        day("winebar-spanish", WINE_BAR, "Spanish evening", "ערב ספרדי", "25:00", "18:00" to "tapas-night", "21:00" to "latin-evening", "23:00" to "wine-hour", week = WeekTemplate.SUNDAY_CLOSED)

        day("eastern-classic", EASTERN_RESTAURANT, "Classic eastern day", "יום מזרחי קלאסי", "23:00", "11:00" to "oud-and-qanun", "15:00" to "silk-road", "18:30" to "mediterranean-sun", "21:00" to "eastern-night", week = WeekTemplate.EVERY_DAY)
        day("eastern-happy", EASTERN_RESTAURANT, "Happy crowd", "קהל שמח", "24:00", "12:00" to "mizrahi-day", "16:00" to "desert-lounge", "19:00" to "mizrahi-day", "21:30" to "eastern-celebration", week = WeekTemplate.EVERY_DAY)
        day("eastern-ramadan", EASTERN_RESTAURANT, "Ramadan", "רמדאן", "25:00", "16:00" to "oud-and-qanun", "18:00" to "ramadan-nights", "22:00" to "eastern-night", week = WeekTemplate.EVERY_DAY)

        day("fashion-boutique", FASHION, "Boutique", "בוטיק", "20:00", "09:30" to "boutique", "13:00" to "shop-window", "17:00" to "weekend-groove")
        day("fashion-young", FASHION, "Young and loud enough", "צעיר ותוסס", "21:00", "10:00" to "street-style", "13:00" to "summer-sale", "17:00" to "runway")
        day("fashion-elegant", FASHION, "Quiet elegance", "אלגנטיות שקטה", "19:00", "10:00" to "design-space", "14:00" to "boutique", week = WeekTemplate.SUNDAY_CLOSED)

        day("market-day", SUPERMARKET, "All-day market", "יום בסופר", "22:00", "07:00" to "fresh-bread", "10:00" to "easy-shopping", "15:00" to "afternoon-energy", "18:00" to "summer-sale", "20:30" to "easy-shopping")
        day("market-friday", SUPERMARKET, "Friday rush", "הלחץ של שישי", "15:00", "07:00" to "easy-shopping", "09:00" to "modern-hasidic", "12:30" to "towards-shabbat")

        day("books-quiet", BOOKSHOP, "Quiet shelves", "מדפים שקטים", "19:00", "09:30" to "baroque-morning", "12:00" to "reading-corner", "16:00" to "lofi-afternoon")
        day("books-warm", BOOKSHOP, "Warm and folky", "חם ואקוסטי", "20:00", "10:00" to "folk-shelf", "14:00" to "reading-corner", "17:30" to "soft-jazz", week = WeekTemplate.SUNDAY_CLOSED)

        day("gifts-day", GIFTS, "Flowers all day", "פרחים כל היום", "19:00", "09:00" to "garden-of-gifts", "13:00" to "easy-shopping", "16:30" to "folk-shelf")
        day("gifts-stylish", GIFTS, "Stylish gifts", "מתנות מעוצבות", "20:00", "10:00" to "design-space", "14:00" to "boutique", "18:00" to "garden-of-gifts", week = WeekTemplate.SUNDAY_CLOSED)

        day("home-showroom", HOME_DESIGN, "Showroom", "אולם תצוגה", "19:00", "10:00" to "design-space", "13:00" to "lobby-piano", "16:00" to "shop-window")
        day("home-cozy", HOME_DESIGN, "Cozy home", "בית חם", "19:00", "10:00" to "folk-shelf", "14:00" to "easy-shopping", "17:00" to "lobby-piano", week = WeekTemplate.SUNDAY_CLOSED)

        day("kids-play", KIDS_STORE, "Play day", "יום של משחק", "19:00", "09:30" to "happy-kids", "13:30" to "lullaby-corner", "16:00" to "toy-shop")
        day("kids-gentle", KIDS_STORE, "Gentle with babies", "עדין לתינוקות", "18:00", "09:30" to "lullaby-corner", "14:00" to "happy-kids", week = WeekTemplate.SUNDAY_CLOSED)

        day("judaica-day", JUDAICA, "Pleasant day", "יום נעים", "19:00", "09:00" to "hasidic-warmth", "13:00" to "klezmer-tales", "16:00" to "modern-hasidic")
        day("judaica-heritage", JUDAICA, "East and west", "מזרח ומערב", "19:00", "09:00" to "sephardi-heritage", "13:00" to "hasidic-warmth", "17:00" to "sephardi-heritage")
        day("judaica-friday", JUDAICA, "Friday", "יום שישי", "14:00", "08:30" to "hasidic-warmth", "11:30" to "towards-shabbat")

        day("salon-day", HAIR_SALON, "Salon day", "יום במספרה", "19:00", "09:00" to "soft-jazz", "12:00" to "shop-window", "16:00" to "weekend-groove")
        day("salon-cool", HAIR_SALON, "Cool and calm", "קריר ורגוע", "20:00", "09:00" to "lofi-afternoon", "13:00" to "boutique", "17:00" to "street-style", week = WeekTemplate.SUNDAY_CLOSED)

        day("spa-day", SPA, "Day of rest", "יום של מנוחה", "20:00", "09:00" to "treatment-room", "12:00" to "forest-spa", "16:00" to "deep-calm")
        day("spa-east", SPA, "Eastern journey", "מסע למזרח", "21:00", "09:00" to "yoga-studio", "12:00" to "eastern-silence", "17:00" to "deep-calm", week = WeekTemplate.EVERY_DAY)

        day("clinic-day", CLINIC, "Reassuring day", "יום רגוע", "19:00", "08:00" to "waiting-room", "12:00" to "reading-corner", "16:00" to "waiting-room")
        day("clinic-classic", CLINIC, "Classical waiting room", "חדר המתנה קלאסי", "18:00", "08:00" to "baroque-morning", "11:00" to "lobby-piano", "15:00" to "quiet-focus", week = WeekTemplate.SUNDAY_CLOSED)

        day("office-focus", OFFICE, "Focus day", "יום של ריכוז", "18:00", "08:30" to "baroque-morning", "10:30" to "quiet-focus", "14:00" to "afternoon-energy", "16:30" to "lofi-afternoon")
        day("office-soft", OFFICE, "Soft background", "רקע רך", "18:00", "08:30" to "quiet-focus", "13:00" to "reading-corner", "16:00" to "cool-down", week = WeekTemplate.SUNDAY_CLOSED)

        day("hotel-classic", HOTEL, "Classic lobby", "לובי קלאסי", "24:00", "06:30" to "morning-cafe", "10:00" to "lobby-piano", "15:00" to "grand-hotel", "18:00" to "soft-jazz", "21:30" to "night-lounge", week = WeekTemplate.EVERY_DAY)
        day("hotel-modern", HOTEL, "Modern lobby", "לובי מודרני", "25:00", "07:00" to "morning-cafe", "11:00" to "reception", "16:00" to "desert-lounge", "18:30" to "rooftop-sunset", "22:00" to "night-lounge", week = WeekTemplate.EVERY_DAY)

        day("gym-day", GYM, "Active day", "יום פעיל", "22:00", "06:30" to "neon-workout", "09:30" to "yoga-studio", "12:00" to "weekend-groove", "17:00" to "active-hour", "21:00" to "cool-down")
        day("gym-studio", GYM, "Studio day", "יום בסטודיו", "21:00", "07:00" to "yoga-studio", "11:00" to "cool-down", "16:00" to "neon-workout", "20:00" to "yoga-studio", week = WeekTemplate.SUNDAY_CLOSED)

        day("event-wedding", EVENT_HALL, "Hasidic wedding", "חתונה חסידית", "25:00", "18:30" to "reception", "20:30" to "simcha", week = WeekTemplate.EVERY_DAY)
        day("event-eastern", EVENT_HALL, "Eastern celebration", "חגיגה מזרחית", "26:00", "19:00" to "reception", "21:00" to "mizrahi-day", "22:30" to "eastern-celebration", week = WeekTemplate.EVERY_DAY)
        day("event-gala", EVENT_HALL, "Gala evening", "ערב גאלה", "25:00", "18:30" to "grand-hotel", "20:00" to "reception", "21:30" to "ballroom", "23:00" to "active-hour", week = WeekTemplate.EVERY_DAY)
        all = out
    }
}
