package com.storescore.engine.catalog

import com.storescore.engine.catalog.BusinessType.*
import com.storescore.engine.model.L10n

/** [icon] is a key the UI maps to its own artwork. */
enum class BusinessType(val title: L10n, val icon: String) {
    CAFE(L10n("Cafe", "בית קפה"), "coffee"),
    RESTAURANT(L10n("Restaurant", "מסעדה"), "restaurant"),
    BAKERY(L10n("Bakery", "מאפייה"), "bakery"),
    WINE_BAR(L10n("Wine bar", "בר יין"), "wine"),
    EASTERN_RESTAURANT(L10n("Middle Eastern restaurant", "מסעדה מזרחית"), "eastern_food"),
    FASHION(L10n("Fashion shop", "חנות אופנה"), "hanger"),
    SUPERMARKET(L10n("Supermarket", "סופרמרקט"), "cart"),
    BOOKSHOP(L10n("Bookshop", "חנות ספרים"), "book"),
    GIFTS(L10n("Gifts and flowers", "מתנות ופרחים"), "gift"),
    HOME_DESIGN(L10n("Home and furniture", "עיצוב הבית"), "lamp"),
    KIDS_STORE(L10n("Kids store", "חנות ילדים"), "toy"),
    JUDAICA(L10n("Judaica shop", "חנות יודאיקה"), "judaica"),
    HAIR_SALON(L10n("Hair salon", "מספרה"), "scissors"),
    SPA(L10n("Spa and treatments", "ספא וטיפולים"), "spa"),
    CLINIC(L10n("Clinic waiting room", "מרפאה וחדר המתנה"), "clinic"),
    OFFICE(L10n("Office", "משרד"), "office"),
    HOTEL(L10n("Hotel lobby", "לובי מלון"), "hotel"),
    GYM(L10n("Gym and studio", "חדר כושר וסטודיו"), "gym"),
    EVENT_HALL(L10n("Event hall", "אולם אירועים"), "party"),
}

data class WeightedStyle(val styleId: String, val weight: Int)

/** A tap-and-play choice: a pool of related styles the endless mode draws from, heavier ones more often. */
data class Preset(
    val id: String,
    val name: L10n,
    val description: L10n,
    val businessTypes: Set<BusinessType>,
    val styles: List<WeightedStyle>,
    val icon: String,
    val color: String,
)

object Presets {
    /** Every icon and colour key a preset may carry, so the UI can check it covers them all. */
    val iconKeys = setOf("sunrise", "coffee", "wine", "piano", "guitar", "sax", "bag", "disco", "spa", "leaf", "waves", "office", "book", "toy", "moon", "oud", "drum", "clarinet", "candle", "dance", "hotel", "snow", "sun", "headphones", "city", "violin", "party", "globe", "flower")
    val colorKeys = setOf("amber", "rose", "teal", "indigo", "sage", "sand", "plum", "slate", "coral", "gold", "sky", "olive")

    val all: List<Preset>
    private val byId: Map<String, Preset>

    private val list = ArrayList<Preset>()

    /** A recipe with its named ensembles, all in one feel: null for the plain recipe, else the feel's slug. */
    private fun group(family: String, weight: Int, feel: String?): List<WeightedStyle> {
        val fam = Styles.family(family) ?: error("No style family $family")
        val picked = if (feel == null) fam.plainIds else fam.styleIds.filter { it.endsWith("_$feel") }
        check(picked.size >= 2) { "$family has no feel $feel" }
        return picked.map { WeightedStyle(it, weight) }
    }

    private class Mix { val styles = ArrayList<WeightedStyle>() }
    private fun Mix.f(family: String, weight: Int = 2, feel: String? = null) { styles += group(family, weight, feel) }

    private fun p(id: String, en: String, he: String, dEn: String, dHe: String, icon: String, color: String, vararg types: BusinessType, mix: Mix.() -> Unit) {
        list += Preset(id, L10n(en, he), L10n(dEn, dHe), types.toSet(), Mix().apply(mix).styles, icon, color)
    }

    init {
        p("morning-cafe", "Morning Cafe", "קפה של בוקר", "Bossa, warm guitar and a gentle start.", "בוסה נובה, גיטרה חמה ופתיחה נעימה ליום.", "sunrise", "amber", CAFE, BAKERY, HOTEL, RESTAURANT, BOOKSHOP) { f("bossa-cafe", 3); f("morning-guitar", 3); f("sunday-loop"); f("wooden-table", 1, "evening") }
        p("soft-jazz", "Soft Jazz", "ג'אז רך", "Brushes, piano and an unhurried sax.", "מברשות, פסנתר וסקסופון בלי למהר.", "sax", "indigo", CAFE, RESTAURANT, WINE_BAR, HOTEL, BOOKSHOP, HAIR_SALON) { f("cool-brushes", 3); f("dinner-jazz", 3); f("jazz-waltz"); f("jazz-duo", 1) }
        p("boutique", "Boutique", "בוטיק", "Slow, stylish beats for a well-dressed shop.", "ביטים איטיים ומסוגננים לחנות מוקפדת.", "bag", "plum", FASHION, HAIR_SALON, HOME_DESIGN, GIFTS) { f("boutique-beat", 3); f("beauty-counter", 3); f("concept-store"); f("luxury-strings", 1) }
        p("deep-calm", "Deep Calm", "רוגע עמוק", "Long tones, singing metal and room to breathe.", "צלילים ארוכים, מתכת שרה ומקום לנשום.", "spa", "teal", SPA, CLINIC) { f("singing-bowls", 3); f("ocean-air", 3); f("breath-choir"); f("still-piano") }
        p("quiet-focus", "Quiet Focus", "ריכוז שקט", "Steady and even, never in the way.", "יציב ואחיד, אף פעם לא מפריע.", "office", "slate", OFFICE, CLINIC, BOOKSHOP) { f("clear-desk", 3); f("desk-guitar"); f("quiet-strings"); f("calm-clinic", 1) }
        p("oud-and-qanun", "Oud and Qanun", "עוּד וקאנון", "A classic takht in true maqam, quarter tones and all.", "הרכב מזרחי קלאסי במקאמים אמיתיים, עם רבעי טונים.", "oud", "gold", EASTERN_RESTAURANT, CAFE, HOTEL) { f("cairo-cafe", 3); f("damascus-yard", 3); f("shaded-courtyard"); f("open-desert", 1) }
        p("hasidic-warmth", "Hasidic Warmth", "חום חסידי", "Heartfelt nigunim for a pleasant day in the shop.", "ניגונים מהלב ליום נעים בחנות.", "clarinet", "coral", JUDAICA, BAKERY, GIFTS, BOOKSHOP) { f("judaica-shop", 3); f("tish-nigun"); f("shabbat-table"); f("hasidic-waltz") }
        p("mediterranean-sun", "Mediterranean Sun", "שמש ים תיכונית", "Bouzouki, mandolin and salty air.", "בוזוקי, מנדולינה ואוויר של ים.", "sun", "sky", RESTAURANT, CAFE, EASTERN_RESTAURANT, HOTEL) { f("tel-aviv-shore", 3); f("greek-islands"); f("taverna"); f("trattoria") }
        p("lofi-afternoon", "Lo-fi Afternoon", "לו-פיי של צהריים", "Dusty beats and warm keys.", "ביטים מאובקים וקלידים חמים.", "headphones", "rose", CAFE, BOOKSHOP, OFFICE, FASHION, HAIR_SALON) { f("rainy-window", 3); f("study-hall", 3); f("bedroom-guitar"); f("tape-jazz") }
        p("lobby-piano", "Lobby Piano", "פסנתר בלובי", "A gracious grand piano with quiet company.", "פסנתר כנף אצילי בליווי שקט.", "piano", "sand", HOTEL, RESTAURANT, CLINIC, HOME_DESIGN, EVENT_HALL) { f("lobby-piano", 3); f("corner-piano"); f("terrace-guitar", 1); f("nocturne") }
        p("happy-kids", "Happy Kids", "ילדים שמחים", "Ukulele, whistles and good spirits.", "יוקללי, שריקות והרבה מצב רוח.", "toy", "coral", KIDS_STORE) { f("ukulele-jump", 3); f("family-outing", 3); f("xylophone-safari"); f("whistle-walk") }
        p("weekend-groove", "Weekend Groove", "גרוב של סוף שבוע", "Disco and funk with a friendly push.", "דיסקו ופאנק עם דחיפה חברית.", "disco", "plum", FASHION, SUPERMARKET, GYM, HAIR_SALON, EVENT_HALL) { f("nu-disco-floor", 3); f("vintage-soul"); f("funk-corner"); f("denim-groove") }

        p("fresh-bread", "Fresh Bread", "לחם טרי", "Bright acoustic tunes for the first customers.", "מנגינות אקוסטיות בהירות ללקוחות הראשונים.", "sunrise", "sand", BAKERY, CAFE, SUPERMARKET) { f("bakery-ukulele", 3); f("spring-market"); f("handmade"); f("weekend-basket", 1) }
        p("paris-table", "Paris Table", "שולחן בפריז", "Accordion waltzes and acoustic swing.", "ואלסים של אקורדיון וסווינג אקוסטי.", "coffee", "rose", CAFE, BAKERY, WINE_BAR, RESTAURANT) { f("paris-bistro", 3); f("paris-swing"); f("golden-years", 1) }
        p("candle-dinner", "Candlelit Dinner", "ארוחה לאור נרות", "Tender jazz for tables of two.", "ג'אז עדין לשולחנות של שניים.", "candle", "plum", RESTAURANT, WINE_BAR, HOTEL) { f("blue-ballad", 3); f("dinner-jazz", 3, "candlelit"); f("bossa-cafe", 2, "evening"); f("trattoria", 1, "evening") }
        p("wine-hour", "Wine Hour", "שעת יין", "Low light, modal jazz and deep chairs.", "אור נמוך, ג'אז מודאלי וכורסאות עמוקות.", "wine", "plum", WINE_BAR, HOTEL, RESTAURANT) { f("wine-bar", 3); f("after-midnight", 2); f("noir-alley", 1); f("modal-blue") }
        p("bistro-lunch", "Bistro Lunch", "צהריים בביסטרו", "Light swing and soul while plates keep moving.", "סווינג וסול קלילים בזמן שהצלחות זזות.", "coffee", "olive", RESTAURANT, CAFE) { f("brunch-soul", 3); f("cocktail-lounge"); f("havana-table"); f("vibes-quartet", 1) }
        p("tapas-night", "Tapas Night", "ערב טאפאס", "Spanish guitars and cajon.", "גיטרות ספרדיות וקחון.", "guitar", "coral", RESTAURANT, WINE_BAR) { f("tapas-bar", 3); f("beach-rumba"); f("cuban-night", 1) }
        p("burger-blues", "Burgers and Blues", "המבורגר ובלוז", "Easygoing shuffles, organ and soul.", "שאפל זורם, אורגן וסול.", "guitar", "slate", RESTAURANT) { f("grill-blues", 3); f("organ-trio"); f("vintage-soul"); f("dust-road-blues", 1) }
        p("asian-kitchen", "Asian Kitchen", "מטבח אסייתי", "Clean, elegant and gently Japanese.", "נקי, אלגנטי ועם נגיעה יפנית.", "globe", "teal", RESTAURANT) { f("sushi-counter", 3); f("silk-lantern"); f("kyoto-rain") }
        p("italian-table", "Italian Table", "שולחן איטלקי", "Mandolins and old-fashioned charm.", "מנדולינות וקסם של פעם.", "wine", "olive", RESTAURANT) { f("trattoria", 3); f("napoli-window", 3) }
        p("latin-evening", "Latin Evening", "ערב לטיני", "Bolero, cha-cha and warm brass.", "בולרו, צ'ה צ'ה וכלי נשיפה חמים.", "dance", "coral", RESTAURANT, WINE_BAR, HOTEL, EVENT_HALL) { f("latin-lounge", 3); f("havana-table", 3); f("cuban-night") }

        p("shop-window", "Shop Window", "חלון ראווה", "Smooth house with polish.", "האוס חלק ומלוטש.", "city", "indigo", FASHION, HAIR_SALON, HOME_DESIGN) { f("window-house", 3); f("soft-house", 3); f("rooftop") }
        p("summer-sale", "Summer Sale", "מבצעי קיץ", "Sunny pop with plenty of bounce.", "פופ שטוף שמש עם הרבה קפיציות.", "sun", "coral", FASHION, SUPERMARKET, KIDS_STORE, GIFTS) { f("summer-pop", 3); f("tropical-air"); f("indie-rack") }
        p("runway", "Runway", "על המסלול", "Cool, confident and electronic.", "קריר, בטוח בעצמו ואלקטרוני.", "bag", "slate", FASHION, GYM) { f("catwalk", 3); f("quiet-machine", 1, "lively"); f("nu-disco-floor") }
        p("street-style", "Street Style", "סטייל רחוב", "Laid-back beats with attitude.", "ביטים משוחררים עם גישה.", "headphones", "slate", FASHION, HAIR_SALON) { f("street-beats", 3); f("denim-groove"); f("vinyl-soul"); f("corner-store") }
        p("easy-shopping", "Easy Shopping", "קניות בנחת", "Friendly, familiar-feeling and light.", "ידידותי, מוכר וקליל.", "bag", "sky", SUPERMARKET, GIFTS, HOME_DESIGN, BAKERY, CLINIC) { f("weekend-basket", 3); f("check-in"); f("wooden-table"); f("corner-store", 1) }
        p("design-space", "Design Space", "חלל מעוצב", "Modern, sparse and thoughtful.", "מודרני, דליל ומחושב.", "city", "sand", HOME_DESIGN, FASHION, GIFTS, OFFICE) { f("concept-store", 3); f("slow-circuit"); f("soft-keys", 1); f("light-pulse") }
        p("garden-of-gifts", "Garden of Gifts", "גן של מתנות", "Harp, flute and fresh flowers.", "נבל, חליל ופרחים טריים.", "flower", "rose", GIFTS, BOOKSHOP, SPA) { f("afternoon-tea", 3); f("story-time"); f("floating-harp"); f("rose-petals") }
        p("reading-corner", "Reading Corner", "פינת קריאה", "Pages, piano and a comfortable chair.", "דפים, פסנתר וכורסה נוחה.", "book", "olive", BOOKSHOP, OFFICE, CLINIC) { f("corner-piano", 3); f("three-still-pieces"); f("quiet-harbour"); f("front-room") }
        p("folk-shelf", "Folk Shelf", "מדף הפולק", "Fingerpicked songs and open air.", "פריטה עדינה ואוויר פתוח.", "guitar", "sage", BOOKSHOP, CAFE, HOME_DESIGN, GIFTS) { f("slow-river", 3); f("morning-guitar"); f("high-meadow"); f("handmade", 1) }

        p("forest-spa", "Forest Spa", "ספא ביער", "Wooden sounds, flutes and soft rain.", "צלילי עץ, חלילים וגשם רך.", "leaf", "sage", SPA) { f("rain-forest", 3); f("warm-stones"); f("handpan-room", 3); f("kalimba-bath") }
        p("eastern-silence", "Eastern Silence", "שקט מהמזרח", "Zen gardens and slow breath.", "גני זן ונשימה איטית.", "spa", "sage", SPA, CLINIC) { f("zen-garden", 3); f("mountain-mist"); f("bali-garden", 1) }
        p("yoga-studio", "Yoga Studio", "סטודיו ליוגה", "A calm pulse to move and stretch with.", "דופק רגוע לתנועה ולמתיחות.", "leaf", "teal", SPA, GYM) { f("yoga-flow", 3); f("handpan-room"); f("warm-stones") }
        p("treatment-room", "Treatment Room", "חדר טיפולים", "Floating harp, soft pads, nothing sudden.", "נבל מרחף, פדים רכים, בלי הפתעות.", "waves", "sky", SPA, CLINIC, HAIR_SALON) { f("floating-harp", 3); f("glow"); f("ocean-air"); f("deep-work", 1) }
        p("waiting-room", "Waiting Room", "חדר המתנה", "Reassuring music that passes the time gently.", "מוזיקה מרגיעה שמעבירה את הזמן בנעימים.", "waves", "sage", CLINIC, OFFICE) { f("calm-clinic", 3); f("glass-morning"); f("quiet-strings"); f("front-room", 1) }

        p("afternoon-energy", "Afternoon Energy", "אנרגיה לאחר הצהריים", "A light push through the sleepy hours.", "דחיפה קלה בשעות המנומנמות.", "office", "sky", OFFICE, FASHION, SUPERMARKET) { f("light-pulse", 3); f("marimba-loops"); f("check-in") }
        p("baroque-morning", "Baroque Morning", "בוקר בארוקי", "Bright, orderly and elegant.", "בהיר, מסודר ואלגנטי.", "violin", "gold", OFFICE, BOOKSHOP, HOTEL, CLINIC) { f("baroque-focus", 3); f("baroque-sonata"); f("harpsichord-suite"); f("palace-minuet", 1) }
        p("grand-hotel", "Grand Hotel", "גרנד הוטל", "Strings and salon manners.", "כלי קשת ונימוסי סלון.", "hotel", "gold", HOTEL, EVENT_HALL, HOME_DESIGN) { f("grand-lobby", 3); f("string-quartet"); f("wind-serenade"); f("vienna-waltz", 1) }
        p("rooftop-sunset", "Rooftop Sunset", "שקיעה על הגג", "Warm electronics above the city.", "אלקטרוניקה חמה מעל העיר.", "city", "coral", HOTEL, WINE_BAR, FASHION, RESTAURANT) { f("rooftop", 3); f("dub-lounge"); f("orient-suite") }
        p("night-lounge", "Night Lounge", "לאונג' לילי", "Slow, dim and grown-up.", "איטי, אפלולי ובוגר.", "moon", "indigo", WINE_BAR, HOTEL, RESTAURANT) { f("boutique-beat"); f("wine-bar", 3, "groove"); f("night-trio"); f("orient-suite", 1, "quiet") }

        p("mizrahi-day", "Mizrahi Day", "יום מזרחי", "Catchy eastern pop for a happy crowd.", "פופ מזרחי קליט לקהל שמח.", "sun", "gold", EASTERN_RESTAURANT, SUPERMARKET, EVENT_HALL) { f("mizrahi-pop", 3); f("wedding-zaffa", 1); f("baladi-street") }
        p("eastern-night", "Eastern Night", "לילה מזרחי", "Violin, bolero and lantern light.", "כינור, בולרו ואור פנסים.", "moon", "plum", EASTERN_RESTAURANT, WINE_BAR, HOTEL) { f("jaffa-nights", 3); f("levant-ballad"); f("lantern-lounge"); f("alexandria-nights") }
        p("desert-lounge", "Desert Lounge", "לאונג' מדברי", "Ney, slow beats and quarter tones.", "ניי, ביטים איטיים ורבעי טונים.", "drum", "sand", EASTERN_RESTAURANT, HOTEL, SPA, HAIR_SALON) { f("dune-electronica", 3); f("levant-lofi"); f("open-desert"); f("orient-suite") }
        p("eastern-celebration", "Eastern Celebration", "חגיגה מזרחית", "Dabke, Saidi and a full dance floor.", "דבקה, סעידי ורחבה מלאה.", "drum", "coral", EASTERN_RESTAURANT, EVENT_HALL) { f("village-dabke", 3); f("wedding-zaffa"); f("upper-nile"); f("aegean-nine") }
        p("silk-road", "Silk Road", "דרך המשי", "Turkish, Persian and Iraqi colours.", "גוונים טורקיים, פרסיים ועיראקיים.", "oud", "teal", EASTERN_RESTAURANT, GIFTS, HOTEL) { f("bosphorus-ten"); f("persian-garden", 3); f("baghdad-evening") }

        p("simcha", "Simcha", "שמחה", "Hasidic dance music at full joy.", "ריקודים חסידיים במלוא השמחה.", "dance", "gold", EVENT_HALL, JUDAICA) { f("hasidic-dance", 3); f("wedding-joy", 3); f("bulgar"); f("old-hora", 1) }
        p("klezmer-tales", "Klezmer Tales", "סיפורי כליזמר", "Clarinets that laugh and sigh.", "קלרינטים שצוחקים ונאנחים.", "clarinet", "amber", JUDAICA, CAFE, BOOKSHOP) { f("shtetl-evening", 3); f("klezmer-set"); f("yiddish-theatre") }
        p("towards-shabbat", "Towards Shabbat", "לקראת שבת", "Friday calm before the candles.", "רוגע של יום שישי לפני הנרות.", "candle", "sand", JUDAICA, BAKERY, GIFTS, CAFE, SUPERMARKET) { f("shabbat-table", 3); f("chuppah-walk"); f("honey-apple", 1); f("judaica-shop", 2, "in-major") }
        p("sephardi-heritage", "Sephardi Heritage", "מורשת ספרדית", "Piyut and romance, with real maqam.", "פיוט ורומנסה, במקאם אמיתי.", "oud", "olive", JUDAICA, EASTERN_RESTAURANT) { f("sephardi-piyut", 3); f("sephardi-romance", 3); f("jerusalem-stone") }
        p("modern-hasidic", "Modern Hasidic", "חסידי עכשווי", "Polished, upbeat and heartfelt.", "מלוטש, קצבי ומהלב.", "headphones", "sky", JUDAICA, SUPERMARKET, KIDS_STORE) { f("hasidic-pop", 3); f("melave-malka"); f("sukkah-guests", 1) }

        p("lullaby-corner", "Lullaby Corner", "פינת שיר ערש", "Soft little bells for strollers and babies.", "פעמונים קטנים ורכים לעגלות ולתינוקות.", "moon", "sky", KIDS_STORE, CLINIC) { f("cradle-song", 3); f("music-box-nap", 3) }
        p("toy-shop", "Toy Shop", "חנות צעצועים", "Marches, circuses and tiny astronauts.", "מצעדים, קרקס ואסטרונאוטים קטנים.", "toy", "amber", KIDS_STORE) { f("toy-parade", 3); f("tiny-circus"); f("space-toys") }

        p("active-hour", "Active Hour", "שעה פעילה", "House with lift for moving bodies.", "האוס שמרים, לגוף בתנועה.", "dance", "coral", GYM, FASHION, EVENT_HALL) { f("piano-lift", 3); f("mirror-ball"); f("catwalk") }
        p("cool-down", "Cool Down", "שחרור", "Easy pulses after the effort.", "דופק נינוח אחרי המאמץ.", "waves", "teal", GYM, SPA, OFFICE) { f("slow-circuit", 3); f("orbit"); f("cloud-beats", 1) }
        p("neon-workout", "Neon Workout", "אימון ניאון", "Retro synths with steady drive.", "סינתיסייזרים בסגנון רטרו, עם דחף יציב.", "disco", "indigo", GYM) { f("night-drive", 3, "lively"); f("tropical-air"); f("broken-beat") }

        p("ballroom", "Ballroom", "אולם נשפים", "Swing and waltzes for guests in good shoes.", "סווינג וואלסים לאורחים בנעליים יפות.", "party", "gold", EVENT_HALL, HOTEL) { f("ballroom-swing", 3); f("golden-years"); f("vienna-waltz") }
        p("reception", "Reception", "קבלת פנים", "Elegant background while guests arrive.", "רקע אלגנטי בזמן שהאורחים מגיעים.", "party", "rose", EVENT_HALL, HOTEL) { f("cocktail-lounge", 3); f("jazz-waltz"); f("grand-lobby", 1); f("dinner-jazz") }
        p("around-the-world", "Around the World", "מסביב לעולם", "West Africa, the Andes and Kingston in one afternoon.", "מערב אפריקה, האנדים וקינגסטון באחר צהריים אחד.", "globe", "olive", CAFE, GIFTS, BOOKSHOP, RESTAURANT) { f("kora-river"); f("andes-wind"); f("kingston-sun"); f("summer-terrace") }
        p("winter-holiday", "Winter Holiday", "חג חורפי", "Fireside swing and snowy tunes.", "סווינג ליד האח ומנגינות של שלג.", "snow", "sky", CAFE, GIFTS, SUPERMARKET, FASHION, HOTEL) { f("fireside-jazz", 3); f("snow-sleigh") }
        p("quiet-christmas", "Quiet Christmas", "חג מולד שקט", "Candlelight, soft choir and falling snow.", "אור נרות, מקהלה רכה ושלג יורד.", "candle", "rose", HOTEL, GIFTS, RESTAURANT, CAFE) { f("christmas-eve", 3); f("winter-window") }
        p("jewish-holidays", "Holiday Season", "חגי ישראל", "Warm tunes for the Jewish holidays.", "מנגינות חמות לחגי ישראל.", "candle", "amber", JUDAICA, SUPERMARKET, BAKERY, GIFTS) { f("sukkah-guests"); f("hanukkah-lights"); f("seder-night"); f("harvest-day") }
        p("ramadan-nights", "Ramadan Nights", "לילות רמדאן", "Lantern-lit music after sunset.", "מוזיקה לאור פנסים, אחרי השקיעה.", "moon", "teal", EASTERN_RESTAURANT) { f("ramadan-evening", 3); f("shaded-courtyard"); f("old-muwashah") }

        all = list.toList()
        byId = all.associateBy { it.id }
        list.clear()
    }

    fun find(id: String): Preset? = byId[id]
    fun get(id: String): Preset = byId[id] ?: throw NoSuchElementException("Unknown preset: $id")

    /** The twelve a newcomer sees. */
    val beginner: List<Preset> = listOf(
        "morning-cafe", "soft-jazz", "boutique", "deep-calm", "quiet-focus", "oud-and-qanun",
        "hasidic-warmth", "mediterranean-sun", "lofi-afternoon", "lobby-piano", "happy-kids", "weekend-groove",
    ).map(::get)

    /** The preset that starts playing the moment a business type is chosen. */
    fun firstFor(type: BusinessType): Preset = get(openers.getValue(type))

    /** The opener first, then the rest of what suits [type]. */
    fun forBusiness(type: BusinessType): List<Preset> {
        val first = firstFor(type)
        return listOf(first) + all.filter { type in it.businessTypes && it !== first }
    }

    private val openers: Map<BusinessType, String> by lazy {
        mapOf(
            CAFE to "morning-cafe", RESTAURANT to "bistro-lunch", BAKERY to "fresh-bread", WINE_BAR to "wine-hour", EASTERN_RESTAURANT to "oud-and-qanun",
            FASHION to "boutique", SUPERMARKET to "easy-shopping", BOOKSHOP to "reading-corner", GIFTS to "garden-of-gifts", HOME_DESIGN to "design-space",
            KIDS_STORE to "happy-kids", JUDAICA to "hasidic-warmth", HAIR_SALON to "shop-window", SPA to "deep-calm", CLINIC to "waiting-room",
            OFFICE to "quiet-focus", HOTEL to "lobby-piano", GYM to "active-hour", EVENT_HALL to "reception",
        )
    }
}
