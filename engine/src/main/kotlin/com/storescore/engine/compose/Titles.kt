package com.storescore.engine.compose

import com.storescore.engine.model.*

/**
 * Titles are small scenes: an hour, a sight or a sound, set in a place that belongs to the style. Both languages are written side by side
 * as whole phrases, so nothing is declined or translated by rule. Calm and lively music draw on different words.
 */
internal object Titles {
    private class Words(text: String) { val all = text.trim().split(";").map { it.trim().split("|").let { p -> require(p.size == 2) { it.toString() }; L10n(p[0], p[1]) } } }
    /** [places] finish a phrase; [sights] are things one may see or hear in any of them; [targets] follow "for"; [names] stand alone. */
    private class Bank(places: String, calmPlaces: String, livelyPlaces: String, sights: String, targets: String, names: String, calmNames: String, livelyNames: String) {
        val places = Words(places).all; val calmPlaces = Words(calmPlaces).all; val livelyPlaces = Words(livelyPlaces).all
        val sights = Words(sights).all; val targets = Words(targets).all
        val names = Words(names).all; val calmNames = Words(calmNames).all; val livelyNames = Words(livelyNames).all
    }

    // Times of day go with real places only; "Morning after Midnight" is the kind of title that gives a machine away.
    private val times = Words("Morning|בוקר;Afternoon|אחר צהריים;Evening|ערב;Early Evening|תחילת הערב;Late Morning|בוקר מאוחר;First Light|אור ראשון;Autumn Light|אור סתווי").all
    private val calmTimes = Words("Quiet Morning|בוקר שקט;Slow Evening|ערב איטי;The Blue Hour|השעה הכחולה;Last Light|אור אחרון;Clear Night|לילה בהיר;Long Shadows|צללים ארוכים").all
    private val livelyTimes = Words("Bright Morning|בוקר בהיר;Summer Evening|ערב קיץ;Warm Night|לילה חם;Saturday Night|מוצאי שבת;A Fine Day|יום יפה").all
    private val moments = Words("An Hour|שעה אחת;A Chance Meeting|פגישה מקרית;An Old Friend|חבר ותיק;Conversation|שיחה;A Little Secret|סוד קטן").all
    private val calmMoments = Words("Half a Dream|חצי חלום;Unhurried Steps|צעדים נינוחים;A Moment Alone|רגע לבד;Easy Silence|שתיקה נעימה;Quiet Hours|שעות שקטות;A Familiar Face|פנים מוכרות").all
    private val livelyMoments = Words("Laughter|צחוק;Open Windows|חלונות פתוחים;Quick Steps|צעדים מהירים;Good Company|חברה טובה;Dancing Shoes|נעלי ריקוד;Good News|בשורות טובות;First Dance|ריקוד ראשון").all
    private val weekday = setOf(StyleCategory.KIDS, StyleCategory.OFFICE, StyleCategory.SPA)
    /** When a sight is seen; months and hours suit any trade. */
    private val whens = Words("at Dusk|בין הערביים;in April|באפריל;in September|בספטמבר;after the Rain|אחרי הגשם;on a Tuesday|ביום שלישי;in Autumn|בסתיו;in Early Spring|בתחילת האביב;of Long Ago|מפעם;from Memory|מהזיכרון").all

    private val banks: Map<StyleCategory, Bank> by lazy {
        mapOf(
            StyleCategory.CAFE to Bank(
                "at the Corner Café|בבית הקפה שבפינה;on the Terrace|על המרפסת;by the Bakery|ליד המאפייה;at the Window Table|בשולחן שליד החלון;on the Boulevard|בשדרה;across the Counter|מעבר לדלפק;under the Awning|מתחת לסוכך;in the Old Quarter|ברובע הישן",
                "over a Second Cup|על כוס שנייה;before Opening|לפני הפתיחה;behind the Steam|מאחורי האדים",
                "at the Long Table|סביב השולחן הארוך;on a Busy Street|ברחוב סואן;at Brunch|בארוחת בוקר מאוחרת",
                "Teaspoons|כפיות;Small Talk|שיחת חולין;Warm Bread|לחם חם;Two Cups|שני ספלים;Fresh Flowers|פרחים טריים;The Regulars|הלקוחות הקבועים;Folded Newspapers|עיתונים מקופלים",
                "a Full Table|לשולחן מלא;the First Customer|ללקוח הראשון;Two Spoons|לשתי כפיות;a Corner Table|לשולחן בפינה;the Baker|לאופה",
                "Cinnamon and Honey|קינמון ודבש;The House Blend|תערובת הבית;Butter and Jam|חמאה וריבה;Table for Two|שולחן לשניים;One More Coffee|עוד קפה אחד;Orange Peel|קליפת תפוז",
                "Milk Foam|קצף חלב;Nowhere to Be|אין לאן למהר;The Last Croissant|הקרואסון האחרון",
                "Fresh from the Oven|היישר מהתנור;Hot and Sweet|חם ומתוק;Lunch Is Ready|ארוחת הצהריים מוכנה",
            ),
            StyleCategory.RETAIL to Bank(
                "in the Shop Window|בחלון הראווה;on the Avenue|בשדרה;in the Arcade|בפסאז';at the Mirror|מול המראה;on the Second Floor|בקומה השנייה;at the Boutique|בבוטיק;in the Design District|ברובע העיצוב;around the Corner|מעבר לפינה",
                "behind the Curtain|מאחורי הווילון;before the Doors Open|לפני פתיחת הדלתות;in Soft Focus|במיקוד רך",
                "on the Runway|על המסלול;in New Colors|בצבעים חדשים;in the City Lights|באורות העיר",
                "Linen and Silk|פשתן ומשי;New Shoes|נעליים חדשות;Reflections|השתקפויות;Clean Lines|קווים נקיים;Paper Bags|שקיות נייר;Bright Buttons|כפתורים צבעוניים;Passing Faces|פנים חולפות",
                "a New Coat|למעיל חדש;the Weekend|לסוף השבוע;the City|לעיר;a First Impression|לרושם ראשון;the Window Dresser|למעצבת החלונות",
                "New Season|עונה חדשה;Made to Measure|לפי מידה;The Right Shade|הגוון הנכון;Off the Rack|ישר מהקולב;Silver Thread|חוט כסף;Something Blue|משהו כחול",
                "Cashmere|קשמיר;Just Looking|רק מסתכלים;Understated|בלי להתאמץ",
                "Walk Like That|ללכת ככה;Showtime|זמן הופעה;Bold Stripes|פסים נועזים",
            ),
            StyleCategory.SPA to Bank(
                "in Warm Water|במים חמימים;on Smooth Stone|על אבן חלקה;by the Lagoon|ליד הלגונה;among the Reeds|בין קני הסוף;in the Steam Room|בחדר האדים;under the Willow|מתחת לערבה;by the Spring|ליד המעיין;in the Bamboo Garden|בגן הבמבוק",
                "between Breaths|בין נשימה לנשימה;at Low Tide|בשעת שפל;with Eyes Closed|בעיניים עצומות",
                "at Sunrise|בזריחה;on the Open Shore|על החוף הפתוח;in the Fresh Air|באוויר הצח",
                "Ripples|אדוות;White Linen|פשתן לבן;Light Mist|ערפל קל;Falling Petals|עלי כותרת נושרים;Still Water|מים שקטים;Distant Bells|פעמונים רחוקים;Wet Leaves|עלים רטובים",
                "a Slow Breath|לנשימה איטית;Tired Shoulders|לכתפיים עייפות;a Quiet Mind|לראש שקט;the Tide|לגאות;an Empty Hour|לשעה פנויה",
                "Lavender|לבנדר;Eucalyptus|אקליפטוס;Deep Rest|מנוחה עמוקה;River Stones|אבני נחל;Salt and Light|מלח ואור;Floating|לצוף",
                "Exhale|נשיפה;Letting Go|להרפות;Weightless|בלי משקל",
                "Waking Slowly|להתעורר לאט;Stretch|מתיחה;Clear Skies|שמיים בהירים",
            ),
            StyleCategory.HOTEL to Bank(
                "in the Lobby|בלובי;on the Top Floor|בקומה העליונה;by the Pool|ליד הבריכה;at the Piano Bar|בבר הפסנתר;by the Revolving Door|ליד הדלת המסתובבת;above the City|מעל העיר;on the Marble Stairs|על מדרגות השיש;in the Winter Garden|בגן החורף",
                "after Midnight|אחרי חצות;at Late Check-In|בקבלת אורחים מאוחרת;in Room Twelve|בחדר שתים עשרה",
                "on the Rooftop|על הגג;at the Cocktail Hour|בשעת הקוקטיילים;in the Ballroom|באולם הנשפים",
                "Crystal Light|אור קריסטל;Postcards|גלויות;Familiar Strangers|זרים מוכרים;Tall Windows|חלונות גבוהים;Leather Armchairs|כורסאות עור;White Orchids|סחלבים לבנים;Quiet Elegance|אלגנטיות שקטה",
                "a Late Guest|לאורח מאוחר;the Night Porter|לשוער הלילה;an Honored Guest|לאורח כבוד;a City View|לנוף העיר;the Concierge|לקונסיירז'",
                "Do Not Disturb|נא לא להפריע;Room with a View|חדר עם נוף;The Grand Staircase|גרם המדרגות הגדול;Second Honeymoon|ירח דבש שני;Skyline|קו הרקיע;Room Key|מפתח החדר",
                "Turndown Service|מיטה מוצעת;Velvet Chairs|כיסאות קטיפה;The Long Corridor|המסדרון הארוך",
                "Champagne at Eight|שמפניה בשמונה;Arrivals|הגעות;Bon Voyage|נסיעה טובה",
            ),
            StyleCategory.OFFICE to Bank(
                "at the Desk|ליד שולחן העבודה;by the Tall Window|ליד החלון הגבוה;in the Reading Room|בחדר הקריאה;in the Library|בספרייה;in the Meeting Room|בחדר הישיבות;on the Quiet Floor|בקומה השקטה;in the Studio|בסטודיו",
                "between the Lines|בין השורות;on a Clean Page|על דף חלק;in Deep Focus|בריכוז עמוק;before the First Call|לפני השיחה הראשונה;in the Margins|בשולי הדף",
                "on Launch Day|ביום ההשקה;in Full Swing|בשיא הקצב;at the Finish Line|על קו הסיום",
                "Sharp Pencils|עפרונות מחודדים;Good Ideas|רעיונות טובים;Blue Ink|דיו כחול;Open Notebooks|מחברות פתוחות;Clear Thoughts|מחשבות צלולות;Neat Columns|טורים מסודרים;Small Steps|צעדים קטנים",
                "a Clear Desk|לשולחן נקי;the Long Project|לפרויקט ארוך;a Fresh Start|להתחלה חדשה;the Night Shift|למשמרת הלילה;an Open Notebook|למחברת פתוחה",
                "First Draft|טיוטה ראשונה;Page One|עמוד ראשון;The Outline|ראשי פרקים;One Thing at a Time|דבר אחד בכל פעם;Checked Off|סומן ובוצע;Work in Progress|עבודה בתהליך",
                "Steady Hands|ידיים יציבות;No Meetings Today|היום אין פגישות;Paper and Light|נייר ואור",
                "Momentum|תנופה;Done by Noon|מוכן עד הצהריים;Green Light|אור ירוק",
            ),
            StyleCategory.KIDS to Bank(
                "in the Sandbox|בארגז החול;in the Tree House|בבית העץ;on the Playground|בגן השעשועים;at the Pond|ליד הברכה;in the Garden|בגינה;over the Rainbow Bridge|מעל גשר הקשת;in the Backyard|בחצר האחורית",
                "at Bedtime|לפני השינה;in the Toy Box|בארגז הצעצועים;under the Blanket|מתחת לשמיכה;on a Cloud|על ענן",
                "behind the Couch|מאחורי הספה;in the Toy Box|בארגז הצעצועים;on the Carousel|על הקרוסלה;in the Puddles|בתוך השלוליות;at the Circus|בקרקס",
                "Balloons|בלונים;Soap Bubbles|בועות סבון;A Little Snail|שבלול קטן;Colored Chalk|גירים צבעוניים;Paper Boats|סירות נייר;Teddy Bears|דובונים;Ladybugs|חיפושיות",
                "a Small Elephant|לפיל קטן;a Paper Boat|לסירת נייר;Ten Little Fingers|לעשר אצבעות קטנות;a Curious Cat|לחתול סקרן;the Tooth Fairy|לפיית השיניים",
                "Pancake Morning|בוקר של פנקייקים;The Yellow Kite|העפיפון הצהוב;Hide and Seek|מחבואים;Two Left Socks|שתי גרביים שמאליות;The Rocking Horse|סוס הנדנדה;Building Blocks|קוביות משחק",
                "Sleepy Teddy|דובי מנומנם;Moon Pajamas|פיג'מה של ירח;Nap Time|זמן מנוחה",
                "Hop, Skip and Jump|קפיצה ועוד קפיצה;Silly Hats|כובעים מצחיקים;Birthday Parade|מצעד יום הולדת",
            ),
            StyleCategory.MIDDLE_EASTERN to Bank(
                "in the Old City|בעיר העתיקה;in the Courtyard|בחצר;by the Fountain|ליד המזרקה;at the City Gate|בשער העיר;in the Spice Market|בשוק התבלינים;at the Oasis|בנווה המדבר;beneath the Date Palms|מתחת לדקלים;on the Caravan Road|בדרך השיירות",
                "under a Desert Moon|תחת ירח מדברי;behind the Lattice|מאחורי המשרבייה;in the Evening Shade|בצל הערב",
                "in the Market|בשוק;at the Village Feast|בחגיגת הכפר;on the Busy Quay|על הרציף ההומה",
                "Copper Lamps|מנורות נחושת;Jasmine|יסמין;A Caravan|שיירה;Woven Carpets|שטיחים ארוגים;Rose Water|מי ורדים;Silk Scarves|צעיפי משי;Ripe Pomegranates|רימונים בשלים",
                "a Desert Night|ללילה במדבר;the Coffee Seller|למוכר הקפה;an Old Oud|לעוד ישן;the Weaver|לאורגת;a Welcome Guest|לאורח רצוי",
                "Cardamom|הל;Saffron and Smoke|זעפרן ועשן;The Storyteller|מספר הסיפורים;Orange Blossom|פריחת התפוז;Coffee over Coals|קפה על גחלים;Seven Gates|שבעה שערים",
                "Night of Jasmine|ליל יסמין;The Sleeping Dunes|הדיונות הישנות;Longing for Home|געגוע הביתה",
                "Drums at the Gate|תופים בשער;Dance of the Scarves|ריקוד הצעיפים;The Big Welcome|קבלת פנים חמה",
            ),
            StyleCategory.HASIDIC to Bank(
                "in the Courtyard|בחצר;around the Table|סביב השולחן;on the Way Home|בדרך הביתה;in the Old Town|בעיירה;in the Rebbe's House|בבית הרבי;by the Bookcase|ליד ארון הספרים;at the Gathering|בהתוועדות;in the Study Hall|בבית המדרש",
                "by Candlelight|לאור הנרות;at the Third Meal|בסעודה שלישית;as Shabbat Departs|בצאת השבת",
                "at the Wedding|בחתונה;under the Canopy|מתחת לחופה;in the Big Circle|במעגל הגדול",
                "Candles|נרות;Old Melodies|ניגונים ישנים;Warm Hearts|לבבות חמים;Open Doors|דלתות פתוחות;A White Tablecloth|מפה לבנה;Generations|דורות;Blessings|ברכות",
                "the Bride and Groom|לחתן ולכלה;a Festive Table|לשולחן חג;the Road|לדרך;Good Friends|לחברים טובים;the Grandfather|לסבא",
                "From the Heart|מן הלב;Song without Words|שיר בלי מילים;Father to Son|מאב לבן;The Third Verse|הבית השלישי;Homecoming|השיבה הביתה;A Good Week|שבוע טוב",
                "Yearning|כיסופים;Quiet Prayer|תפילה בלחש;The Last Candle|הנר האחרון",
                "Dance in a Circle|ריקוד במעגל;Great Joy|שמחה גדולה;Mazal Tov|מזל טוב;Hand in Hand|יד ביד;Until Morning|עד הבוקר",
            ),
            StyleCategory.MEDITERRANEAN to Bank(
                "by the Pier|ליד המזח;on the Island|באי;above the Bay|מעל המפרץ;in the Lemon Grove|בפרדס הלימונים;on the White Steps|על המדרגות הלבנות;at the Harbor|בנמל;in the Vineyard|בכרם;along the Promenade|לאורך הטיילת",
                "at the Quiet Cove|במפרצון השקט;at Siesta Time|בשעת סייסטה;where the Boats Sleep|במקום שבו ישנות הסירות",
                "in the Village Square|בכיכר הכפר;at the Fish Market|בשוק הדגים;at the Summer Festival|בפסטיבל הקיץ",
                "Fishing Boats|סירות דיג;Blue Shutters|תריסים כחולים;White Sails|מפרשים לבנים;Olive Trees|עצי זית;Sea Breeze|רוח ים;Fishing Nets|רשתות דיג;Bougainvillea|בוגנוויליה",
                "the Fisherman|לדייג;a Blue Door|לדלת כחולה;the Last Ferry|למעבורת האחרונה;a Long Lunch|לארוחת צהריים ארוכה;the Sea|לים",
                "Salt on the Skin|מלח על העור;Olives and Wine|זיתים ויין;The Lighthouse|המגדלור;Bread, Oil, Thyme|לחם, שמן, זעתר;Southern Light|אור דרומי;Water's Edge|שפת הים",
                "Slow Boat|סירה איטית;The Tide Remembers|הגאות זוכרת;Whitewashed Walls|קירות מסוידים",
                "Barefoot Dance|ריקוד יחף;Plates and Guitars|צלחות וגיטרות;August|אוגוסט",
            ),
            StyleCategory.JAZZ to Bank(
                "on Fifth Street|ברחוב החמישי;in the Basement Club|במועדון המרתף;at the Bar|על הבר;in the Back Room|בחדר האחורי;on the Last Train|ברכבת האחרונה;Uptown|בצפון העיר;by the Stage Door|ליד כניסת האמנים;in a Yellow Taxi|במונית צהובה",
                "past Closing Time|אחרי הסגירה;in Low Light|באור עמום;under One Lamp|תחת מנורה אחת",
                "on the Dance Floor|על רחבת הריקודים;in Swing Time|בקצב הסווינג;at the Late Show|במופע המאוחר",
                "Blue Smoke|עשן כחול;Polished Shoes|נעליים מצוחצחות;Neon Rain|גשם וניאון;Loose Change|כסף קטן;Unfinished Stories|סיפורים לא גמורים;Old Records|תקליטים ישנים;Half Smiles|חצאי חיוכים",
                "the Night Owls|לציפורי הלילה;an Empty Chair|לכיסא ריק;the Bartender|לברמן;a Rainy Window|לחלון גשום;the Old Saxophone|לסקסופון הישן",
                "One for the Road|אחת לדרך;The Usual Table|השולחן הקבוע;Crooked Tie|עניבה עקומה;Two Drinks Later|שני משקאות אחר כך;The Alibi|האליבי;Hat on the Rack|כובע על הקולב",
                "Closing Time|שעת סגירה;Almost Midnight|כמעט חצות;Slow Taxi|מונית איטית",
                "Shoes on Fire|נעליים בוערות;Brass and Sass|כלי נשיפה וחוצפה;Take the Stairs|קחו את המדרגות",
            ),
            StyleCategory.CLASSICAL to Bank(
                "in the Salon|בסלון;in the Palace Garden|בגן הארמון;by the Fountain|ליד המזרקה;among the Statues|בין הפסלים;in the Pavilion|בביתן;at the Concert Hall|באולם הקונצרטים;in the Gallery|בגלריה;along the Colonnade|לאורך שדרת העמודים",
                "for a Winter Evening|לערב חורף;in the Empty Theater|בתיאטרון הריק;by the Fireplace|ליד האח",
                "at the Ball|בנשף;on the Grand Avenue|בשדרה הגדולה;in the Royal Stables|באורוות המלך",
                "Swans|ברבורים;Handwritten Letters|מכתבים בכתב יד;Silk Gowns|שמלות משי;Portraits|דיוקנאות;Marble Columns|עמודי שיש;Garden Paths|שבילי גן;Tall Candles|נרות גבוהים",
                "a Quiet Salon|לסלון שקט;the Countess|לרוזנת;Four Hands|לארבע ידיים;a Porcelain Clock|לשעון חרסינה;an Old Portrait|לדיוקן ישן",
                "The Garden Gate|שער הגן;Pressed Flowers|פרחים מיובשים;The Visitor|האורח;Three Rooms|שלושה חדרים;The Inkwell|קסת הדיו;Rosewood|עץ ורד",
                "The Empty Ballroom|אולם הנשפים הריק;Evening Star|כוכב הערב;Unsent Letter|מכתב שלא נשלח",
                "The Hunting Party|מסע הציד;Carriage Ride|נסיעה בכרכרה;The Masked Guest|האורח במסכה",
            ),
            StyleCategory.LOFI to Bank(
                "on the Night Bus|באוטובוס הלילה;on the Rooftop|על הגג;at the Bus Stop|בתחנת האוטובוס;on the Windowsill|על אדן החלון;by the Bookshelf|ליד מדף הספרים;in the Next Room|בחדר הסמוך;at the Kitchen Table|ליד שולחן המטבח;on the Fourth Floor|בקומה הרביעית",
                "at 2 AM|בשתיים בלילה;under the Desk Lamp|מתחת למנורת השולחן;with the Lights Off|באור כבוי;in Headphones|באוזניות",
                "on the Way to School|בדרך לבית הספר;in the Arcade|באולם המשחקים;on a Skateboard|על סקייטבורד",
                "Raindrops|טיפות גשם;Sticky Notes|פתקים;Old Cassettes|קלטות ישנות;Houseplants|עציצים;City Lights|אורות העיר;Unread Messages|הודעות שלא נקראו;Library Books|ספרים מהספרייה",
                "an Open Window|לחלון פתוח;the Night Bus|לאוטובוס הלילה;a Sleepy Cat|לחתול מנומנם;a Night of Study|ללילה של לימודים;Nobody in Particular|לאף אחד במיוחד",
                "Instant Noodles|נודלס;Borrowed Hoodie|קפוצ'ון מושאל;Side B|צד ב';Low Battery|סוללה חלשה;Chapter Three|פרק שלישי;Lukewarm Tea|תה פושר",
                "Half Asleep|חצי ישן;Faded Photo|תמונה דהויה;Snooze|עוד חמש דקות",
                "Skipping Stones|קפיצות אבן במים;Orange Soda|משקה תפוזים;No Homework|בלי שיעורי בית",
            ),
            StyleCategory.ELECTRONIC to Bank(
                "above the City|מעל העיר;in Low Orbit|במסלול נמוך;through Glass|מבעד לזכוכית;on the Expressway|בכביש המהיר;in the Tunnel|במנהרה;beyond the Grid|מעבר לרשת;at the Observatory|במצפה הכוכבים;on Another Planet|בכוכב אחר",
                "in Zero Gravity|בלי כוח כבידה;on Standby|במצב המתנה;in Slow Motion|בהילוך איטי",
                "on the Dance Floor|על רחבת הריקודים;in Full Color|בצבע מלא;under Strobe Lights|באור מהבהב",
                "Neon Signs|שלטי ניאון;Satellites|לוויינים;Glowing Lines|קווים זוהרים;Mirrors|מראות;Signals|אותות;Pixels|פיקסלים;Northern Lights|זוהר צפוני",
                "the Night Drive|לנסיעת לילה;a Distant Star|לכוכב רחוק;the Last Satellite|ללוויין האחרון;a Glass City|לעיר מזכוכית;Tomorrow|למחר",
                "Afterglow|זוהר מאוחר;Night Drive|נסיעת לילה;Pulse|דופק;Horizon Line|קו האופק;Blue Circuit|מעגל כחול;Prism|מנסרה",
                "Drifting|סחיפה;Signal from Afar|אות ממרחק;Sleep Mode|מצב שינה",
                "Overdrive|הילוך גבוה;Lift Off|המראה;All Lights On|כל האורות דולקים",
            ),
            StyleCategory.ACOUSTIC to Bank(
                "on the Front Porch|במרפסת הקדמית;by the Campfire|ליד המדורה;along the Creek|לאורך הפלג;in the Meadow|באחו;down the Valley|במורד העמק;at the Cabin|בבקתה;on the Dirt Road|בדרך העפר;under the Oak|מתחת לאלון",
                "by the Lake|ליד האגם;at Day's End|בסוף היום;in the Hammock|בערסל",
                "at the County Fair|ביריד;on the Hay Wagon|על עגלת החציר;on the Open Road|בכביש הפתוח",
                "Fireflies|גחליליות;Wildflowers|פרחי בר;Wool Blankets|שמיכות צמר;Worn Boots|מגפיים שחוקים;Pine Trees|עצי אורן;Handmade Things|דברים בעבודת יד;Birdsong|שירת ציפורים",
                "the Old Dog|לכלב הזקן;a Wooden Chair|לכיסא עץ;the Neighbors|לשכנים;an Old Guitar|לגיטרה ישנה;the Harvest|לקציר",
                "Homemade Bread|לחם ביתי;Backroads|דרכי עפר;The Wooden Bridge|גשר העץ;Long Way Home|הדרך הארוכה הביתה;Second Verse|בית שני;Patchwork|שמיכת טלאים",
                "Fading Embers|גחלים לוחשות;Quiet Fields|שדות שקטים;Rocking Chair|כיסא נדנדה",
                "Boots and Strings|מגפיים ומיתרים;Barn Dance|ריקוד באסם;Clap Along|מחיאות כפיים",
            ),
            StyleCategory.WORLD to Bank(
                "at the Night Market|בשוק הלילה;on the Old Road|בדרך הישנה;in the Highlands|ברמה הגבוהה;by the Great River|ליד הנהר הגדול;at the Crossroads|בצומת הדרכים;across the Plains|במישורים;in the Port Town|בעיר הנמל;at the Teahouse|בבית התה",
                "in the Temple Garden|בגן המקדש;before the Monsoon|לפני המונסון;in the Mountain Pass|במעבר ההרים",
                "at the Carnival|בקרנבל;in the Village Circle|במעגל הכפר;on the Crowded Ferry|במעבורת העמוסה",
                "Paper Lanterns|פנסי נייר;Clay Pots|כדי חרס;Painted Masks|מסכות צבועות;Travelers|מטיילים;Distant Drums|תופים רחוקים;Kingfishers|שלדגים;Spice Boats|סירות תבלינים",
                "the Traveler|למטייל;a Wooden Boat|לסירת עץ;the Far Shore|לחוף הרחוק;the Rainy Season|לעונת הגשמים;the Drum Maker|לבונה התופים",
                "The Long Journey|המסע הארוך;Maps and Tea|מפות ותה;Red Earth|אדמה אדומה;The Mask Maker|בונה המסכות;Border Town|עיירת גבול;Silk and Salt|משי ומלח",
                "The Quiet Temple|המקדש השקט;River at Night|נהר בלילה;Stone Garden|גן אבנים",
                "Carnival Morning Parade|תהלוכת הקרנבל;Many Drums|תופים רבים;Dust and Dancing|אבק וריקודים",
            ),
            StyleCategory.SEASONAL to Bank(
                "at the Family Table|סביב השולחן המשפחתי;in the Town Square|בכיכר העיר;at Grandmother's House|בבית של סבתא;in the Kitchen|במטבח;on the Holiday Eve|בערב החג;at the Front Door|בפתח הבית;at the Holiday Market|בשוק החג;down the Decorated Street|ברחוב המקושט",
                "by Candlelight|לאור הנרות;after the Guests Leave|אחרי שהאורחים הולכים;by the Warm Stove|ליד התנור החם",
                "at the Family Party|במסיבה המשפחתית;with All the Cousins|עם כל בני הדודים;in the Holiday Parade|בתהלוכת החג",
                "Wrapped Gifts|מתנות עטופות;Festive Lights|אורות חגיגיים;Honey Cakes|עוגות דבש;Garlands|זרים;Family Recipes|מתכונים משפחתיים;Old Songs|שירים ישנים;Shining Eyes|עיניים נוצצות",
                "the Holidays|לחג;the Whole Family|לכל המשפחה;a Set Table|לשולחן ערוך;the Youngest Child|לקטן שבבית;a New Year|לשנה חדשה",
                "Honey and Apples|דבש ותפוחים;Everyone Home|כולם בבית;The Good Dishes|הכלים היפים;The Guest List|רשימת האורחים;Family Photo|תמונה משפחתית;Season's Song|שיר העונה",
                "The Quiet Holiday|חג שקט;Warm Hands|ידיים חמות;The Last Guest|האורח האחרון",
                "Open House|בית פתוח;The Big Feast|הסעודה הגדולה;Raise a Glass|הרימו כוסית",
            ),
        )
    }

    /** Snow belongs to the sleigh-bell styles and nowhere else in the seasonal book, which also holds spring, harvest and desert feasts. */
    private val winter = Words("First Snow|שלג ראשון;Sleigh Ride|נסיעה במזחלת;Mittens|כפפות צמר;Roasted Chestnuts|ערמונים קלויים;Frost on the Window|כפור על החלון;Hot Cider|סיידר חם;Snow Lanterns|פנסים בשלג;White Rooftops|גגות לבנים").all

    private fun lively(s: StyleSpec): Boolean {
        val t = s.tags.map { it.lowercase() }
        val score = (s.energy - 0.45) * 4 + t.count { it in setOf("festive", "energetic", "playful", "groovy", "bright") } - t.count { it in setOf("calm", "dreamy", "wistful", "spiritual", "nostalgic", "mysterious", "focus") }
        return score > 0
    }

    fun make(style: StyleSpec, seed: Long): L10n {
        val rng = Rng(Rng.derive(seed, "title"))
        val b = banks.getValue(style.category)
        val up = lively(style)
        val moods = if (up) b.livelyPlaces else b.calmPlaces
        val threes = style.rhythm.beats == 3 || style.rhythm == RhythmId.HASIDIC_WALTZ
        return when (rng.weighted(floatArrayOf(0.42f, 0.36f, 0.11f, 0.11f))) {
            0 -> {
                val timed = (times + if (up) livelyTimes else calmTimes).filter { it.en != "Saturday Night" || style.category !in weekday }
                if (rng.chance(0.55f)) join(rng.pick(timed), rng.pick(b.places.filter { "Night" !in it.en && "Last" !in it.en && "Eve" !in it.en && "Lamp" !in it.en }))
                else join(rng.pick(moments + if (up) livelyMoments else calmMoments), rng.pick(b.places + moods))
            }
            1 -> {
                val x = rng.pick(b.sights)
                when (rng.nextInt(5)) {
                    0, 1 -> join(x, rng.pick(b.places + moods))
                    2, 3 -> join(x, rng.pick(whens))
                    else -> { val y = rng.pick(b.sights.filter { it != x && !it.en.startsWith("A ") }); L10n("${x.en} and ${y.en}", "${x.he} ו${y.he}") }
                }
            }
            2 -> {
                val forms = arrayListOf(L10n("Song", "שיר"), L10n("Tune", "מנגינה"))
                if (threes) { forms.add(L10n("Waltz", "ואלס")); forms.add(L10n("Little Waltz", "ואלס קטן")) }
                if (style.category == StyleCategory.HASIDIC) forms.add(L10n("Nigun", "ניגון"))
                if (!up) forms.add(L10n("Serenade", "סרנדה")) else forms.add(L10n("Dance", "ריקוד"))
                val f = rng.pick(forms); val t = rng.pick(b.targets)
                L10n("${f.en} for ${t.en}", "${f.he} ${t.he}")
            }
            else -> rng.pick(if (style.rhythm == RhythmId.SLEIGH && rng.chance(0.6f)) winter else b.names + if (up) b.livelyNames else b.calmNames)
        }
    }

    private fun join(a: L10n, b: L10n) = L10n("${a.en} ${b.en}", "${a.he} ${b.he}")
}
