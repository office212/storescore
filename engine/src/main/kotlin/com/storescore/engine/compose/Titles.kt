package com.storescore.engine.compose

import com.storescore.engine.model.*

/**
 * Titles from word banks: adjective + noun, or noun + place. Hebrew nouns carry gender and number
 * (m, f singular; M, F plural) and every adjective has all four forms, so agreement is always right.
 */
internal object Titles {
    private class Noun(val en: String, val he: String, val form: Int)
    private class Adj(val en: String, val he: List<String>)

    private fun nouns(s: String) = s.trim().split(";").map { it.trim().split("|").let { p -> Noun(p[0], p[1], "mfMF".indexOf(p[2])) } }
    private fun adjs(s: String) = s.trim().split(";").map { it.trim().split("|").let { p -> Adj(p[0], p[1].split("/").also { f -> require(f.size == 4) { p[0] } }) } }
    private fun places(s: String) = s.trim().split(";").map { it.trim().split("|").let { p -> p[0] to p[1] } }

    private val commonNouns = nouns(
        "Lanterns|פנסים|M;Window|חלון|m;Ribbon|סרט|m;Garden|גינה|f;Letters|מכתבים|M;Harbor|נמל|m;Balcony|מרפסת|f;Compass|מצפן|m;Feather|נוצה|f;Pebbles|חלוקי נחל|M;Orchard|פרדס|m;Echoes|הדים|M;Bridge|גשר|m;Cloud|ענן|m;Pathway|שביל|m;Breeze|רוח|f",
    )
    private val commonAdjs = adjs(
        "Quiet|שקט/שקטה/שקטים/שקטות;Golden|זהוב/זהובה/זהובים/זהובות;Gentle|עדין/עדינה/עדינים/עדינות;Distant|רחוק/רחוקה/רחוקים/רחוקות;Bright|בהיר/בהירה/בהירים/בהירות;Hidden|נסתר/נסתרת/נסתרים/נסתרות;Drifting|נודד/נודדת/נודדים/נודדות;Slow|איטי/איטית/איטיים/איטיות;Warm|חמים/חמימה/חמימים/חמימות;Silver|כסוף/כסופה/כסופים/כסופות;" +
            "Little|קטן/קטנה/קטנים/קטנות;Forgotten|נשכח/נשכחת/נשכחים/נשכחות;Blue|כחול/כחולה/כחולים/כחולות;Open|פתוח/פתוחה/פתוחים/פתוחות;Wandering|משוטט/משוטטת/משוטטים/משוטטות;Smiling|מחייך/מחייכת/מחייכים/מחייכות;Early|מוקדם/מוקדמת/מוקדמים/מוקדמות;Painted|צבוע/צבועה/צבועים/צבועות;Patient|סבלני/סבלנית/סבלניים/סבלניות;Weightless|נטול משקל/נטולת משקל/נטולי משקל/נטולות משקל",
    )
    private val commonPlaces = places(
        "at Dawn|עם שחר;at Dusk|בין הערביים;by the River|ליד הנהר;after the Rain|אחרי הגשם;in the Alley|בסמטה;on the Hill|על הגבעה;under the Stars|תחת הכוכבים;before Noon|לפני הצהריים;in Late Autumn|בשלהי הסתיו;across the Square|מעבר לכיכר;near the Station|סמוך לתחנה;in Soft Light|באור רך;on a Side Street|ברחוב צדדי;beyond the Gate|מעבר לשער;in Early Spring|בראשית האביב;at the Corner|בפינת הרחוב",
    )

    private class Bank(n: String, a: String, p: String) { val nouns = Titles.nouns(n); val adjs = Titles.adjs(a); val places = Titles.places(p) }

    private fun bank(c: StyleCategory): Bank = when (c) {
        StyleCategory.CAFE -> Bank(
            "Teaspoons|כפיות|F;Saucer|צלוחית|f;Cinnamon|קינמון|m;Pastry|מאפה|m;Terrace|טרסה|f;Napkins|מפיות|F;Corner Table|שולחן פינתי|m;Awning|סוכך|m;Aroma|ניחוח|m;Crumbs|פירורים|M",
            "Buttery|חמאתי/חמאתית/חמאתיים/חמאתיות;Freshly Baked|טרי/טרייה/טריים/טריות;Unhurried|נינוח/נינוחה/נינוחים/נינוחות;Honeyed|דבשי/דבשית/דבשיים/דבשיות", "over Breakfast|על ארוחת הבוקר;on the Terrace|על המרפסת;between Two Cups|בין שני ספלים;at Table Nine|בשולחן תשע")
        StyleCategory.RETAIL -> Bank(
            "Mannequins|בובות ראווה|F;Mirror|מראה|f;Silhouette|צללית|f;Satin|סאטן|m;Buttons|כפתורים|M;Runway|מסלול|m;Fabric|אריג|m;Escalator|מדרגות נעות|F;Hangers|קולבים|M;Neon Sign|שלט ניאון|m",
            "Tailored|מחויט/מחויטת/מחויטים/מחויטות;Polished|מבריק/מבריקה/מבריקים/מבריקות;Modern|מודרני/מודרנית/מודרניים/מודרניות;Weekend|קליל/קלילה/קלילים/קלילות", "in the Window|בחלון הראווה;on the Avenue|בשדרה;in New Colors|בצבעים חדשים;on Saturday Night|במוצאי שבת")
        StyleCategory.SPA -> Bank(
            "Stillness|דומייה|f;Mist|ערפל|m;Lotus|לוטוס|m;Ripples|אדוות|F;Moss|טחב|m;Eucalyptus|אקליפטוס|m;Tide|גאות|f;Linen|פשתן|m;Lagoon|לגונה|f;Bamboo|במבוק|m",
            "Floating|צף/צפה/צפים/צפות;Tranquil|שליו/שלווה/שלווים/שלוות;Deep|עמוק/עמוקה/עמוקים/עמוקות;Breathing|נושם/נושמת/נושמים/נושמות", "in Warm Water|במים חמימים;between Breaths|בין נשימה לנשימה;on Smooth Stone|על אבן חלקה;in Slow Motion|בהילוך איטי")
        StyleCategory.HOTEL -> Bank(
            "Lobby|לובי|m;Chandelier|נברשת|f;Marble|שיש|m;Elevator|מעלית|f;Suitcases|מזוודות|F;Night Porter|שוער לילה|m;Champagne|שמפניה|f;Skyline|קו רקיע|m;Armchair|כורסה|f;Postcards|גלויות|F",
            "Elegant|אלגנטי/אלגנטית/אלגנטיים/אלגנטיות;Crystal|מנצנץ/מנצנצת/מנצנצים/מנצנצות;Discreet|מאופק/מאופקת/מאופקים/מאופקות;Grand|מפואר/מפוארת/מפוארים/מפוארות", "on the Top Floor|בקומה העליונה;at Check-In|בקבלת האורחים;after Midnight|אחרי חצות;in Room Twelve|בחדר שתים עשרה")
        StyleCategory.OFFICE -> Bank(
            "Notebook|מחברת|f;Clockwork|מנגנון|m;Pencils|עפרונות|M;Margins|שוליים|M;Blueprint|שרטוט|m;Outline|מתווה|m;Desk Lamp|מנורת שולחן|f;Pages|דפים|M;Grid|רשת|f;Draft|טיוטה|f",
            "Focused|מרוכז/מרוכזת/מרוכזים/מרוכזות;Clear|צלול/צלולה/צלולים/צלולות;Steady|יציב/יציבה/יציבים/יציבות;Neat|מסודר/מסודרת/מסודרים/מסודרות", "before the Meeting|לפני הפגישה;on a Clean Page|על דף חלק;in Deep Focus|בריכוז עמוק;by the Printer|ליד המדפסת")
        StyleCategory.KIDS -> Bank(
            "Balloons|בלונים|M;Rocking Horse|סוס נדנדה|m;Marbles|גולות|F;Kite|עפיפון|m;Puddles|שלוליות|F;Pancakes|חביתיות|F;Snail|שבלול|m;Pajamas|פיג'מה|f;Bubbles|בועות|F;Hedgehog|קיפוד|m",
            "Bouncy|קופצני/קופצנית/קופצניים/קופצניות;Curious|סקרן/סקרנית/סקרנים/סקרניות;Silly|שובב/שובבה/שובבים/שובבות;Giggling|מצחקק/מצחקקת/מצחקקים/מצחקקות", "in the Sandbox|בארגז החול;on the Carousel|על הקרוסלה;after Nap Time|אחרי שנת הצהריים;up the Ladder|במעלה הסולם")
        StyleCategory.MIDDLE_EASTERN -> Bank(
            "Caravan|שיירה|f;Jasmine|יסמין|m;Courtyard|חצר|f;Minarets|צריחים|M;Saffron|זעפרן|m;Copper Tray|מגש נחושת|m;Cardamom|הל|m;Dunes|דיונות|F;Silk Scarf|צעיף משי|m;Pomegranates|רימונים|M",
            "Scented|ריחני/ריחנית/ריחניים/ריחניות;Eastern|מזרחי/מזרחית/מזרחיים/מזרחיות;Moonlit|מואר ירח/מוארת ירח/מוארי ירח/מוארות ירח;Woven|ארוג/ארוגה/ארוגים/ארוגות", "in the Souk|בשוק;at the Oasis|בנווה המדבר;over Mint Tea|על תה עם נענע;at the City Gate|בשער העיר")
        StyleCategory.HASIDIC -> Bank(
            "Candles|נרות|M;Melody|ניגון|m;Table|טיש|m;Wine Cup|גביע|m;Violin|כינור|m;Circle|מעגל|m;Joy|שמחה|f;Longing|כיסופים|M;Threshold|סף|m;Candlestick|פמוט|m",
            "Heartfelt|לבבי/לבבית/לבביים/לבביות;Dancing|רוקד/רוקדת/רוקדים/רוקדות;Yearning|כמה/כמהה/כמהים/כמהות;Joyful|שמח/שמחה/שמחים/שמחות", "at Sabbath's End|בצאת השבת;in the Courtyard|בחצר;around the Table|סביב השולחן;on the Way Home|בדרך הביתה")
        StyleCategory.MEDITERRANEAN -> Bank(
            "Olives|זיתים|M;Fishing Boat|סירת דייגים|f;Lemon Tree|עץ לימון|m;Shutters|תריסים|M;Anchovies|אנשובי|m;Sails|מפרשים|M;Cove|מפרצון|m;Thyme|קורנית|f;Whitewash|סיד לבן|m;Vineyard|כרם|m",
            "Salty|מלוח/מלוחה/מלוחים/מלוחות;Sunlit|שטוף שמש/שטופת שמש/שטופי שמש/שטופות שמש;Southern|דרומי/דרומית/דרומיים/דרומיות;Barefoot|יחף/יחפה/יחפים/יחפות", "by the Pier|ליד המזח;on the Island|באי;in the Noon Heat|בחום הצהריים;above the Bay|מעל המפרץ")
        StyleCategory.JAZZ -> Bank(
            "Cufflinks|חפתים|M;Taxi|מונית|f;Alibi|אליבי|m;Umbrella|מטרייה|f;Matchbook|קופסת גפרורים|f;Fedora|מגבעת|f;Staircase|גרם מדרגות|m;Barstool|כיסא בר|m;Last Train|רכבת אחרונה|f;Conversation|שיחה|f",
            "Smoky|מעושן/מעושנת/מעושנים/מעושנות;Late|מאוחר/מאוחרת/מאוחרים/מאוחרות;Crooked|עקום/עקומה/עקומים/עקומות;Velvet|קטיפתי/קטיפתית/קטיפתיים/קטיפתיות", "on Fifth Street|ברחוב החמישי;past Closing Time|אחרי הסגירה;in the Basement|במרתף;for Two|לשניים")
        StyleCategory.CLASSICAL -> Bank(
            "Fountain|מזרקה|f;Portrait|דיוקן|m;Colonnade|שדרת עמודים|f;Quill|קולמוס|m;Parlor|טרקלין|m;Swans|ברבורים|M;Rosewood|עץ ורד|m;Fresco|ציור קיר|m;Manuscript|כתב יד|m;Pavilion|ביתן|m",
            "Graceful|חינני/חיננית/חינניים/חינניות;Noble|אצילי/אצילית/אציליים/אציליות;Solemn|חגיגי/חגיגית/חגיגיים/חגיגיות;Pale|חיוור/חיוורת/חיוורים/חיוורות", "in the Salon|בסלון;for a Winter Evening|לערב חורף;among the Statues|בין הפסלים;in Three Rooms|בשלושה חדרים")
        StyleCategory.LOFI -> Bank(
            "Cassette|קלטת|f;Hoodie|קפוצ'ון|m;Rooftop|גג|m;Headphones|אוזניות|F;Sticky Notes|פתקים|M;Raindrops|טיפות גשם|F;Bus Stop|תחנת אוטובוס|f;Houseplant|עציץ|m;Bookshelf|מדף ספרים|m;Noodles|אטריות|F",
            "Sleepy|מנומנם/מנומנמת/מנומנמים/מנומנמות;Faded|דהוי/דהויה/דהויים/דהויות;Hazy|מעורפל/מעורפלת/מעורפלים/מעורפלות;Worn|שחוק/שחוקה/שחוקים/שחוקות", "at 2 AM|בשתיים בלילה;on Repeat|שוב ושוב;behind the Curtain|מאחורי הווילון;on the Night Bus|באוטובוס הלילה")
        StyleCategory.ELECTRONIC -> Bank(
            "Circuit|מעגל חשמלי|m;Signal|אות|m;Prism|מנסרה|f;Orbit|מסלול|m;Pixels|פיקסלים|M;Horizon|אופק|m;Current|זרם|m;Satellite|לוויין|m;Aurora|זוהר צפוני|m;Pulse|דופק|m",
            "Electric|חשמלי/חשמלית/חשמליים/חשמליות;Neon|זרחני/זרחנית/זרחניים/זרחניות;Synthetic|סינתטי/סינתטית/סינתטיים/סינתטיות;Glowing|זוהר/זוהרת/זוהרים/זוהרות", "above the City|מעל העיר;in Low Orbit|במסלול נמוך;through Glass|מבעד לזכוכית;on the Expressway|בכביש המהיר")
        StyleCategory.ACOUSTIC -> Bank(
            "Porch|מרפסת עץ|f;Meadow|אחו|m;Campfire|מדורה|f;Oak|אלון|m;Boots|מגפיים|M;Creek|פלג|m;Sweater|סוודר|m;Hammock|ערסל|m;Lighthouse|מגדלור|m;Fireflies|גחליליות|F",
            "Wooden|מעץ/מעץ/מעץ/מעץ;Rustic|כפרי/כפרית/כפריים/כפריות;Homemade|ביתי/ביתית/ביתיים/ביתיות;Windblown|פרוע/פרועה/פרועים/פרועות", "on the Porch|על המרפסת;along the Fence|לאורך הגדר;in the Clearing|בקרחת היער;down the Valley|במורד העמק")
        StyleCategory.WORLD -> Bank(
            "Monsoon|מונסון|m;Paper Crane|עגור נייר|m;Baobab|באובב|m;Spice Boat|סירת תבלינים|f;Temple Steps|מדרגות המקדש|F;Mask|מסכה|f;Terraces|טרסות|F;Drumbeat|תיפוף|m;Kingfisher|שלדג|m;Clay Pots|כדי חרס|M",
            "Nomadic|נוודי/נוודית/נוודיים/נוודיות;Vast|רחב ידיים/רחבת ידיים/רחבי ידיים/רחבות ידיים;Colorful|צבעוני/צבעונית/צבעוניים/צבעוניות;Ancient|עתיק/עתיקה/עתיקים/עתיקות", "across the Plains|לרוחב המישור;in the Highlands|ברמות הגבוהות;at the Night Market|בשוק הלילה;on the Old Road|בדרך הישנה")
        StyleCategory.SEASONAL -> Bank(
            "Snowflakes|פתיתי שלג|M;Fireplace|קמין|m;Mittens|כפפות|F;Chestnuts|ערמונים|M;Sled|מזחלת|f;Doughnuts|סופגניות|F;Harvest|אסיף|m;Garland|זר|m;Frost|כפור|m;Gift Box|קופסת מתנה|f",
            "Frosted|מושלג/מושלגת/מושלגים/מושלגות;Festive|חגיגי/חגיגית/חגיגיים/חגיגיות;Crackling|מתפצפץ/מתפצפצת/מתפצפצים/מתפצפצות;Twinkling|נוצץ/נוצצת/נוצצים/נוצצות", "by the Fireside|ליד הקמין;on the First Snow|בשלג הראשון;for the Holidays|לחג;at the Winter Market|בשוק החורף")
    }

    fun make(style: StyleSpec, seed: Long): L10n {
        val rng = Rng(Rng.derive(seed, "title"))
        val b = bank(style.category)
        val noun = if (rng.chance(0.62f)) rng.pick(b.nouns) else rng.pick(commonNouns)
        return if (rng.chance(0.58f)) {
            val a = if (rng.chance(0.35f)) rng.pick(b.adjs) else rng.pick(commonAdjs)
            L10n("${a.en} ${noun.en}", "${noun.he} ${a.he[noun.form]}")
        } else {
            val p = if (rng.chance(0.35f)) rng.pick(b.places) else rng.pick(commonPlaces)
            L10n("${noun.en} ${p.first}", "${noun.he} ${p.second}")
        }
    }
}
