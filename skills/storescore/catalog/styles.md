# Styles

Written by `./gradlew :engine:cli --args="catalog <folder>"`; do not edit by hand.

3584 styles in 224 families. Each line: `id` name / Hebrew name; tempo in beats a minute; scale; rhythm; energy from 0 (calm) to 1 (lively); who plays; moods.
Put the `id` behind `style=`. A family has variants, for example with another lead instrument: they are listed under it and are added to the id with `_`. Plain words work as well (`style=calm oud cafe`), and `with=`, `scale=`, `rhythm=`, `bpm=` and `energy=` change any style, so a variant is seldom needed.

## Cafe and Restaurant / קפה ומסעדה

- `bossa-cafe` Bossa Cafe / בוסה בבית הקפה; 116-130; major; bossa; 0.38; nylon_guitar, upright_bass, kit_latin; warm, calm
  - evening sunny in-minor flute flute_evening flute_sunny flute_in-minor flugelhorn flugelhorn_evening flugelhorn_sunny flugelhorn_in-minor vibraphone vibraphone_evening vibraphone_sunny vibraphone_in-minor
- `morning-guitar` Morning Guitar / גיטרה של בוקר; 88-98; major; soft-backbeat; 0.36; steel_guitar, nylon_guitar, acoustic_bass, kit_soft_perc; warm, bright
  - quiet sunny in-six clarinet clarinet_quiet clarinet_sunny clarinet_in-six voice voice_quiet voice_sunny voice_in-six cello cello_quiet cello_sunny cello_in-six
- `paris-swing` Paris Swing / סווינג פריזאי; 150-172; harmonic-minor; swing; 0.56; violin, steel_guitar, upright_bass; playful, groovy, nostalgic
  - candlelit waltz in-major jazz-guitar jazz-guitar_candlelit jazz-guitar_waltz jazz-guitar_in-major clarinet clarinet_candlelit clarinet_waltz clarinet_in-major accordion accordion_candlelit accordion_waltz accordion_in-major
- `corner-piano` Corner Piano / פסנתר בפינה; 72-84; major; none; 0.24; upright_piano; calm, warm
  - rainy-day waltz lush cello cello_rainy-day cello_waltz cello_lush clarinet clarinet_rainy-day clarinet_waltz clarinet_lush voice voice_rainy-day voice_waltz voice_lush
- `brunch-soul` Brunch Soul / סול של בראנץ'; 84-96; mixolydian; soul; 0.48; wurli, rhodes, finger_bass, kit_acoustic; warm, groovy
  - quiet lively bluesy tenor-sax tenor-sax_quiet tenor-sax_lively tenor-sax_bluesy e-guitar e-guitar_quiet e-guitar_lively e-guitar_bluesy flute flute_quiet flute_lively flute_bluesy
- `paris-bistro` Paris Bistro / ביסטרו פריזאי; 132-150; harmonic-minor; waltz; 0.44; accordion, nylon_guitar, upright_bass; nostalgic, romantic
  - candlelit sunny swung violin violin_candlelit violin_sunny violin_swung clarinet clarinet_candlelit clarinet_sunny clarinet_swung mandolin mandolin_candlelit mandolin_sunny mandolin_swung
- `trattoria` Trattoria / טרטוריה; 126-142; major; slow-6-8; 0.42; mandolin, nylon_guitar, acoustic_bass; romantic, warm
  - evening lively waltz accordion accordion_evening accordion_lively accordion_waltz violin violin_evening violin_lively violin_waltz clarinet clarinet_evening clarinet_lively clarinet_waltz
- `wine-bar` Wine Bar / בר יין; 66-78; dorian; swing-ballad; 0.28; tenor_sax, rhodes, upright_bass, kit_brush; elegant, calm, mysterious
  - latin groove lively muted-trumpet muted-trumpet_latin muted-trumpet_groove muted-trumpet_lively jazz-guitar jazz-guitar_latin jazz-guitar_groove jazz-guitar_lively vibraphone vibraphone_latin vibraphone_groove vibraphone_lively
- `havana-table` Havana Table / שולחן בהוואנה; 108-120; dorian; cha-cha; 0.54; flute, grand_piano, upright_bass, kit_latin; groovy, warm
  - evening lively in-major trumpet trumpet_evening trumpet_lively trumpet_in-major violin violin_evening violin_lively violin_in-major guitar guitar_evening guitar_lively guitar_in-major
- `dinner-jazz` Dinner Jazz / ג'אז לארוחת ערב; 104-120; major; swing; 0.38; grand_piano, upright_bass, kit_brush; elegant, warm
  - candlelit latin bluesy alto-sax alto-sax_candlelit alto-sax_latin alto-sax_bluesy jazz-guitar jazz-guitar_candlelit jazz-guitar_latin jazz-guitar_bluesy clarinet clarinet_candlelit clarinet_latin clarinet_bluesy
- `bakery-ukulele` Bakery Ukulele / יוקללי במאפייה; 104-116; major; pop-straight; 0.54; whistle, ukulele, acoustic_bass, kit_cajon; playful, bright
  - morning swung quiet glockenspiel glockenspiel_morning glockenspiel_swung glockenspiel_quiet ukulele ukulele_morning ukulele_swung ukulele_quiet clarinet clarinet_morning clarinet_swung clarinet_quiet
- `tapas-bar` Tapas Bar / בר טאפאס; 104-118; phrygian-dominant; rumba-flamenca; 0.60; nylon_guitar, fretless_bass, kit_cajon; energetic, warm
  - candlelit in-major slow-build flute flute_candlelit flute_in-major flute_slow-build trumpet trumpet_candlelit trumpet_in-major trumpet_slow-build violin violin_candlelit violin_in-major violin_slow-build
- `grill-blues` Grill Blues / בלוז על הגריל; 92-106; blues; shuffle; 0.56; clean_electric, organ_jazz, finger_bass, kit_acoustic; groovy, nostalgic
  - slow lively groove old-piano old-piano_slow old-piano_lively old-piano_groove tenor-sax tenor-sax_slow tenor-sax_lively tenor-sax_groove steel-guitar steel-guitar_slow steel-guitar_lively steel-guitar_groove
- `sushi-counter` Sushi Counter / דלפק סושי; 84-94; hirajoshi; downtempo; 0.34; koto, synth_pluck, air_pad, sub_bass, kit_electronic; elegant, calm
  - quiet lively night shakuhachi shakuhachi_quiet shakuhachi_lively shakuhachi_night marimba marimba_quiet marimba_lively marimba_night erhu erhu_quiet erhu_lively erhu_night

## Retail and Fashion / חנויות ואופנה

- `nu-disco-floor` Nu-Disco Floor / דיסקו חדש; 112-120; dorian; disco; 0.68; string_ensemble, clean_electric, analog_pad, finger_bass, kit_acoustic; energetic, groovy
  - evening in-major groove synth synth_evening synth_in-major synth_groove e-guitar e-guitar_evening e-guitar_in-major e-guitar_groove flute flute_evening flute_in-major flute_groove
- `window-house` Window House / האוס בחנות; 118-124; minor; deep-house; 0.58; rhodes, analog_pad, synth_bass, kit_house; elegant, groovy
  - quiet latin sunny voice voice_quiet voice_latin voice_sunny vibraphone vibraphone_quiet vibraphone_latin vibraphone_sunny soprano-sax soprano-sax_quiet soprano-sax_latin soprano-sax_sunny
- `boutique-beat` Boutique Beat / ביט בבוטיק; 78-88; minor; triphop; 0.38; rhodes, string_ensemble, sub_bass, kit_lofi; mysterious, elegant
  - lively modal lush voice voice_lively voice_modal voice_lush muted-trumpet muted-trumpet_lively muted-trumpet_modal muted-trumpet_lush cello cello_lively cello_modal cello_lush
- `catwalk` Catwalk / מסלול תצוגה; 120-126; phrygian; house; 0.74; synth_lead, synth_pluck, synth_bass, kit_house; energetic, elegant
  - half-time deep modal choir choir_half-time choir_deep choir_modal synth-pluck synth-pluck_half-time synth-pluck_deep synth-pluck_modal pizzicato pizzicato_half-time pizzicato_deep pizzicato_modal
- `indie-rack` Indie Rack / אינדי על הקולב; 116-128; major; pop-straight; 0.62; clean_electric, steel_guitar, finger_bass, kit_acoustic; bright, energetic
  - half-time in-minor dance glockenspiel glockenspiel_half-time glockenspiel_in-minor glockenspiel_dance soft-synth soft-synth_half-time soft-synth_in-minor soft-synth_dance old-piano old-piano_half-time old-piano_in-minor old-piano_dance
- `denim-groove` Denim Groove / גרוב בג'ינס; 96-106; minor-pentatonic; funk; 0.64; clean_electric, jazz_guitar, finger_bass, kit_acoustic; groovy, energetic
  - half-time bluesy afro organ organ_half-time organ_bluesy organ_afro brass brass_half-time brass_bluesy brass_afro tenor-sax tenor-sax_half-time tenor-sax_bluesy tenor-sax_afro
- `luxury-strings` Luxury Strings / מיתרים יוקרתיים; 74-84; melodic-minor; downtempo; 0.38; violin, grand_piano, string_ensemble, sub_bass, kit_electronic; elegant, dreamy
  - quiet in-major lively cello cello_quiet cello_in-major cello_lively piano piano_quiet piano_in-major piano_lively voice voice_quiet voice_in-major voice_lively
- `street-beats` Street Beats / ביטים של רחוב; 86-96; minor; hiphop-chill; 0.56; synth_pluck, rhodes, sub_bass, kit_electronic; groovy
  - night lively modal brass brass_night brass_lively brass_modal pizzicato pizzicato_night pizzicato_lively pizzicato_modal kalimba kalimba_night kalimba_lively kalimba_modal
- `summer-pop` Summer Pop / פופ של קיץ; 102-112; major; pop-straight; 0.64; soft_lead, synth_pluck, warm_pad, synth_bass, kit_electronic; bright, energetic
  - latin half-time dance marimba marimba_latin marimba_half-time marimba_dance e-guitar e-guitar_latin e-guitar_half-time e-guitar_dance steel-pan steel-pan_latin steel-pan_half-time steel-pan_dance
- `funk-corner` Funk Corner / פינת פאנק; 100-112; mixolydian; funk; 0.72; brass_section, clean_electric, finger_bass, kit_acoustic; groovy, energetic, playful
  - quiet latin dance alto-sax alto-sax_quiet alto-sax_latin alto-sax_dance wurli wurli_quiet wurli_latin wurli_dance flute flute_quiet flute_latin flute_dance
- `concept-store` Concept Store / חנות קונספט; 90-100; lydian; downtempo; 0.34; marimba, synth_pluck, glass_pad, sub_bass, kit_electronic; elegant, focus
  - quiet in-minor lively felt-piano felt-piano_quiet felt-piano_in-minor felt-piano_lively kalimba kalimba_quiet kalimba_in-minor kalimba_lively pizzicato pizzicato_quiet pizzicato_in-minor pizzicato_lively
- `beauty-counter` Beauty Counter / דלפק היופי; 72-82; dorian; pop-halftime; 0.42; choir_oo, rhodes, warm_pad, synth_bass, kit_electronic; elegant, romantic
  - sunny candlelit groove soft-synth soft-synth_sunny soft-synth_candlelit soft-synth_groove harp harp_sunny harp_candlelit harp_groove soprano-sax soprano-sax_sunny soprano-sax_candlelit soprano-sax_groove
- `weekend-basket` Weekend Basket / סל לסוף השבוע; 98-108; major; soft-backbeat; 0.48; clean_electric, steel_guitar, finger_bass, kit_acoustic; warm, bright
  - quiet latin lively alto-sax alto-sax_quiet alto-sax_latin alto-sax_lively piano piano_quiet piano_latin piano_lively flute flute_quiet flute_latin flute_lively
- `vintage-soul` Vintage Soul / סול של פעם; 106-118; major; soul; 0.62; brass_section, upright_piano, finger_bass, kit_acoustic; nostalgic, groovy, warm
  - slow in-minor swung tenor-sax tenor-sax_slow tenor-sax_in-minor tenor-sax_swung organ organ_slow organ_in-minor organ_swung strings strings_slow strings_in-minor strings_swung

## Spa and Wellness / ספא ורוגע

- `singing-bowls` Singing Metal / מתכת שרה; 48-56; major-pentatonic; none; 0.08; vibraphone_bowed, drone, air_pad; calm, soulful prayer
  - deep flowing modal soft-choir soft-choir_deep soft-choir_flowing soft-choir_modal flute flute_deep flute_flowing flute_modal bells bells_deep bells_flowing bells_modal
- `handpan-room` Handpan Room / חדר ההאנדפאן; 72-82; dorian; frame-drum-slow; 0.24; handpan, warm_pad, fretless_bass, kit_soft_perc; calm, dreamy
  - quiet in-major lively ney ney_quiet ney_in-major ney_lively cello cello_quiet cello_in-major cello_lively kalimba kalimba_quiet kalimba_in-major kalimba_lively
- `zen-garden` Zen Garden / גן זן; 52-62; in-scale; rubato; 0.14; alto_flute, koto; calm, soulful prayer
  - modal flowing dreamy koto koto_modal koto_flowing koto_dreamy erhu erhu_modal erhu_flowing erhu_dreamy singing-bowl singing-bowl_modal singing-bowl_flowing singing-bowl_dreamy
- `ocean-air` Ocean Air / אוויר ים; 50-60; lydian; none; 0.12; soft_lead, warm_pad, air_pad, sub_bass; calm, dreamy
  - deep flowing morning soft-choir soft-choir_deep soft-choir_flowing soft-choir_morning felt-piano felt-piano_deep felt-piano_flowing felt-piano_morning harp harp_deep harp_flowing harp_morning
- `warm-stones` Warm Stones / אבנים חמות; 80-90; minor-pentatonic; downtempo; 0.30; recorder, drone, warm_pad, sub_bass, kit_frame_drums; calm, mysterious
  - quiet afro modal duduk duduk_quiet duduk_afro duduk_modal kalimba kalimba_quiet kalimba_afro kalimba_modal voice voice_quiet voice_afro voice_modal
- `floating-harp` Floating Harp / נבל מרחף; 60-70; major; none; 0.18; harp, string_ensemble; calm, dreamy, elegant
  - waltz modal rainy-day flute flute_waltz flute_modal flute_rainy-day cello cello_waltz cello_modal cello_rainy-day celesta celesta_waltz celesta_modal celesta_rainy-day
- `still-piano` Still Piano / פסנתר ודממה; 58-68; dorian; none-3; 0.14; felt_piano; calm, wistful
  - in-major free-time minimal oboe oboe_in-major oboe_free-time oboe_minimal viola viola_in-major viola_free-time viola_minimal soft-choir soft-choir_in-major soft-choir_free-time soft-choir_minimal
- `mountain-mist` Mountain Mist / ערפל בהרים; 50-60; phrygian-dominant; rubato; 0.16; clarinet, drone, air_pad, fretless_bass; calm, mysterious, soulful prayer
  - modal slow-drum deep cello cello_modal cello_slow-drum cello_deep ney ney_modal ney_slow-drum ney_deep voice voice_modal voice_slow-drum voice_deep
- `rain-forest` Rain Forest / יער אחרי גשם; 70-80; major-pentatonic; frame-drum-slow; 0.24; alto_flute, marimba, air_pad, sub_bass, kit_soft_perc; calm, dreamy
  - quiet in-minor lively recorder recorder_quiet recorder_in-minor recorder_lively kalimba kalimba_quiet kalimba_in-minor kalimba_lively shakuhachi shakuhachi_quiet shakuhachi_in-minor shakuhachi_lively
- `yoga-flow` Yoga Flow / זרימת יוגה; 68-78; mixolydian; indian-keherwa; 0.28; saz, drone, warm_pad, sub_bass, kit_soft_perc; calm, soulful prayer, focus
  - quiet in-minor electronic flute flute_quiet flute_in-minor flute_electronic voice voice_quiet voice_in-minor voice_electronic santur santur_quiet santur_in-minor santur_electronic
- `kalimba-bath` Kalimba Bath / אמבט קלימבה; 76-86; major; none; 0.20; kalimba, warm_pad; calm, dreamy
  - slow waltz in-minor celesta celesta_slow celesta_waltz celesta_in-minor vibraphone vibraphone_slow vibraphone_waltz vibraphone_in-minor clarinet clarinet_slow clarinet_waltz clarinet_in-minor
- `breath-choir` Breath Choir / מקהלת נשימה; 46-56; lydian; none; 0.14; choir_ah, choir_oo, air_pad, sub_bass; calm, soulful prayer, dreamy
  - in-minor flowing morning voice voice_in-minor voice_flowing voice_morning cello cello_in-minor cello_flowing cello_morning singing-bowl singing-bowl_in-minor singing-bowl_flowing singing-bowl_morning
- `bali-garden` Bali Garden / גן בבאלי; 66-76; pelog-like; frame-drum-slow; 0.26; vibraphone, marimba, vibraphone_bowed, kit_soft_perc; calm, mysterious
  - quiet lively free-time glockenspiel glockenspiel_quiet glockenspiel_lively glockenspiel_free-time voice voice_quiet voice_lively voice_free-time kalimba kalimba_quiet kalimba_lively kalimba_free-time

## Hotel and Lobby / מלון ולובי

- `lobby-piano` Lobby Piano / פסנתר בלובי; 78-90; major; none; 0.32; grand_piano; elegant, romantic
  - waltz lush night violin violin_waltz violin_lush violin_night cello cello_waltz cello_lush cello_night flute flute_waltz flute_lush flute_night
- `grand-lobby` Grand Lobby / לובי מפואר; 92-104; major; none; 0.40; violin, viola, string_ensemble, cello; elegant
  - waltz candlelit staccato flute flute_waltz flute_candlelit flute_staccato piano piano_waltz piano_candlelit piano_staccato oboe oboe_waltz oboe_candlelit oboe_staccato
- `cocktail-lounge` Cocktail Lounge / לאונג' קוקטיילים; 106-118; major; bossa; 0.40; vibraphone, rhodes, upright_bass, kit_brush; elegant, nostalgic
  - swung night in-minor flute flute_swung flute_night flute_in-minor jazz-guitar jazz-guitar_swung jazz-guitar_night jazz-guitar_in-minor alto-sax alto-sax_swung alto-sax_night alto-sax_in-minor
- `rooftop` Rooftop / גג במלון; 94-104; dorian; downtempo; 0.46; soprano_sax, rhodes, warm_pad, synth_bass, kit_electronic; elegant, groovy
  - lively quiet latin guitar guitar_lively guitar_quiet guitar_latin voice voice_lively voice_quiet voice_latin muted-trumpet muted-trumpet_lively muted-trumpet_quiet muted-trumpet_latin
- `golden-years` Golden Years / שנות הזהב; 124-138; major; swing; 0.50; clarinet, grand_piano, upright_bass, kit_brush; nostalgic, elegant, playful
  - candlelit waltz latin muted-trumpet muted-trumpet_candlelit muted-trumpet_waltz muted-trumpet_latin violin violin_candlelit violin_waltz violin_latin brass brass_candlelit brass_waltz brass_latin
- `afternoon-tea` Afternoon Tea / תה של אחר הצהריים; 96-108; major; none-3; 0.30; flute, harp; elegant, warm
  - sunny modal variations harp harp_sunny harp_modal harp_variations violin violin_sunny violin_modal violin_variations clarinet clarinet_sunny clarinet_modal clarinet_variations
- `terrace-guitar` Terrace Guitar / גיטרה במרפסת; 74-86; harmonic-minor; none; 0.28; nylon_guitar; romantic, calm
  - latin sunny waltz cello cello_latin cello_sunny cello_waltz oboe oboe_latin oboe_sunny oboe_waltz accordion accordion_latin accordion_sunny accordion_waltz
- `latin-lounge` Latin Lounge / לאונג' לטיני; 88-98; minor; rumba-bolero; 0.38; trumpet_muted, nylon_guitar, upright_bass, kit_latin; romantic, nostalgic
  - in-major lively slow violin violin_in-major violin_lively violin_slow guitar guitar_in-major guitar_lively guitar_slow tenor-sax tenor-sax_in-major tenor-sax_lively tenor-sax_slow
- `after-midnight` After Midnight / אחרי חצות; 58-68; melodic-minor; swing-ballad; 0.26; tenor_sax, grand_piano, upright_bass, kit_brush; mysterious, romantic
  - groove bluesy lively alto-sax alto-sax_groove alto-sax_bluesy alto-sax_lively soprano-sax soprano-sax_groove soprano-sax_bluesy soprano-sax_lively flugelhorn flugelhorn_groove flugelhorn_bluesy flugelhorn_lively
- `check-in` Check-In / צ'ק-אין; 100-110; major; soft-backbeat; 0.44; grand_piano, synth_pluck, warm_pad, finger_bass, kit_electronic; bright, warm
  - quiet lively lush e-guitar e-guitar_quiet e-guitar_lively e-guitar_lush cello cello_quiet cello_lively cello_lush vibraphone vibraphone_quiet vibraphone_lively vibraphone_lush
- `orient-suite` Orient Suite / סוויטה מזרחית; 86-96; double-harmonic; downtempo; 0.40; eastern_violin, analog_pad, sub_bass, kit_electronic, kit_darbuka; mysterious, elegant
  - lively quiet modal oud oud_lively oud_quiet oud_modal ney ney_lively ney_quiet ney_modal qanun qanun_lively qanun_quiet qanun_modal
- `night-trio` Night Bar Trio / טריו לילי בבר; 92-104; mixolydian; swing; 0.40; grand_piano, upright_bass, kit_brush; groovy, elegant
  - slow latin modal organ organ_slow organ_latin organ_modal jazz-guitar jazz-guitar_slow jazz-guitar_latin jazz-guitar_modal vibraphone vibraphone_slow vibraphone_latin vibraphone_modal
- `resort-pool` Resort Pool / בריכה בריזורט; 74-84; major; reggae-one-drop; 0.46; handpan, clean_electric, finger_bass, kit_acoustic; bright, warm
  - latin dance in-minor marimba marimba_latin marimba_dance marimba_in-minor guitar guitar_latin guitar_dance guitar_in-minor flute flute_latin flute_dance flute_in-minor

## Office and Focus / משרד וריכוז

- `clear-desk` Clear Desk / שולחן נקי; 88-98; major; none; 0.28; felt_piano, warm_pad; focus, calm
  - in-minor slow waltz marimba marimba_in-minor marimba_slow marimba_waltz cello cello_in-minor cello_slow cello_waltz vibraphone vibraphone_in-minor vibraphone_slow vibraphone_waltz
- `deep-work` Deep Work / עבודה עמוקה; 56-66; dorian; none; 0.12; rhodes, analog_pad, air_pad, sub_bass; focus, calm, dreamy
  - in-major modal electronic felt-piano felt-piano_in-major felt-piano_modal felt-piano_electronic soft-synth soft-synth_in-major soft-synth_modal soft-synth_electronic cello cello_in-major cello_modal cello_electronic
- `marimba-loops` Marimba Loops / מעגלי מרימבה; 112-124; mixolydian; none; 0.42; marimba, finger_bass; focus, bright
  - evening in-minor in-six clarinet clarinet_evening clarinet_in-minor clarinet_in-six vibraphone vibraphone_evening vibraphone_in-minor vibraphone_in-six pizzicato pizzicato_evening pizzicato_in-minor pizzicato_in-six
- `light-pulse` Light Pulse / דופק קל; 98-108; major; downtempo; 0.40; synth_pluck, analog_pad, synth_bass, kit_electronic; focus, bright
  - quiet in-minor lively felt-piano felt-piano_quiet felt-piano_in-minor felt-piano_lively glockenspiel glockenspiel_quiet glockenspiel_in-minor glockenspiel_lively e-guitar e-guitar_quiet e-guitar_in-minor e-guitar_lively
- `quiet-strings` Quiet Strings / מיתרים שקטים; 64-74; major; none; 0.22; viola, string_ensemble, cello; focus, calm, elegant
  - in-minor staccato waltz clarinet clarinet_in-minor clarinet_staccato clarinet_waltz horn horn_in-minor horn_staccato horn_waltz felt-piano felt-piano_in-minor felt-piano_staccato felt-piano_waltz
- `desk-guitar` Desk Guitar / גיטרה בעבודה; 84-94; major; none; 0.30; nylon_guitar, steel_guitar, acoustic_bass; focus, warm
  - in-minor groove waltz steel-guitar steel-guitar_in-minor steel-guitar_groove steel-guitar_waltz cello cello_in-minor cello_groove cello_waltz kalimba kalimba_in-minor kalimba_groove kalimba_waltz
- `baroque-focus` Baroque Focus / ריכוז בארוקי; 92-104; major; none; 0.38; harpsichord, cello; focus, elegant
  - slow in-minor waltz flute flute_slow flute_in-minor flute_waltz oboe oboe_slow oboe_in-minor oboe_waltz felt-piano felt-piano_slow felt-piano_in-minor felt-piano_waltz
- `soft-keys` Soft Keys / קלידים רכים; 78-88; major; soft-backbeat; 0.30; rhodes, finger_bass, kit_brush; focus, calm, warm
  - latin in-minor lively vibraphone vibraphone_latin vibraphone_in-minor vibraphone_lively jazz-guitar jazz-guitar_latin jazz-guitar_in-minor jazz-guitar_lively clarinet clarinet_latin clarinet_in-minor clarinet_lively
- `calm-clinic` Calm Clinic / המתנה רגועה; 66-76; lydian; none; 0.18; felt_piano, nylon_guitar, warm_pad, acoustic_bass; calm, focus, warm
  - sunny in-six dreamy flute flute_sunny flute_in-six flute_dreamy harp harp_sunny harp_in-six harp_dreamy clarinet clarinet_sunny clarinet_in-six clarinet_dreamy
- `glass-morning` Glass Morning / בוקר שקוף; 72-82; major-pentatonic; none; 0.20; celesta, glass_pad, sub_bass; focus, dreamy
  - in-minor slow slow-build vibraphone vibraphone_in-minor vibraphone_slow vibraphone_slow-build harp harp_in-minor harp_slow harp_slow-build music-box music-box_in-minor music-box_slow music-box_slow-build

## Kids and Family / ילדים ומשפחה

- `ukulele-jump` Ukulele Jump / יוקללי קופץ; 112-124; major; kids-bounce; 0.66; xylophone, ukulele, tuba, kit_soft_perc; playful, bright, energetic
  - quiet swung latin whistle whistle_quiet whistle_swung whistle_latin recorder recorder_quiet recorder_swung recorder_latin clarinet clarinet_quiet clarinet_swung clarinet_latin
- `toy-parade` Toy Parade / מצעד צעצועים; 108-120; major; march; 0.60; whistle, trumpet_muted, accordion, tuba, kit_acoustic; playful, festive
  - waltz in-minor lively trumpet trumpet_waltz trumpet_in-minor trumpet_lively bassoon bassoon_waltz bassoon_in-minor bassoon_lively glockenspiel glockenspiel_waltz glockenspiel_in-minor glockenspiel_lively
- `music-box-nap` Little Bells Nap / פעמונים לשינה; 76-86; major; none-3; 0.14; glockenspiel, celesta; calm, dreamy
  - in-six dreamy morning celesta celesta_in-six celesta_dreamy celesta_morning flute flute_in-six flute_dreamy flute_morning voice voice_in-six voice_dreamy voice_morning
- `xylophone-safari` Xylophone Safari / קסילופון בספארי; 104-116; major-pentatonic; kids-bounce; 0.58; xylophone, bassoon, strings_pizz, tuba, kit_soft_perc; playful, bright
  - afro in-minor swung bassoon bassoon_afro bassoon_in-minor bassoon_swung clarinet clarinet_afro clarinet_in-minor clarinet_swung recorder recorder_afro recorder_in-minor recorder_swung
- `cradle-song` Cradle Song / שיר ערש; 84-96; major; slow-6-8; 0.14; choir_oo, nylon_guitar, acoustic_bass; calm, dreamy, warm
  - waltz in-minor morning flute flute_waltz flute_in-minor flute_morning cello cello_waltz cello_in-minor cello_morning celesta celesta_waltz celesta_in-minor celesta_morning
- `tiny-circus` Tiny Circus / קרקס קטן; 160-178; major; waltz; 0.66; accordion, organ_jazz, tuba, kit_acoustic; playful, festive, nostalgic
  - in-minor marching slow clarinet clarinet_in-minor clarinet_marching clarinet_slow trombone trombone_in-minor trombone_marching trombone_slow xylophone xylophone_in-minor xylophone_marching xylophone_slow
- `whistle-walk` Whistle Walk / טיול בשריקה; 100-112; major; train; 0.52; whistle, banjo, upright_bass, kit_cajon; playful, bright, warm
  - quiet lively in-six ukulele ukulele_quiet ukulele_lively ukulele_in-six clarinet clarinet_quiet clarinet_lively clarinet_in-six mandolin mandolin_quiet mandolin_lively mandolin_in-six
- `space-toys` Space Toys / צעצועים בחלל; 106-118; lydian; pop-straight; 0.58; synth_lead, synth_pluck, synth_bass, kit_electronic; playful, dreamy, energetic
  - quiet dance in-major glockenspiel glockenspiel_quiet glockenspiel_dance glockenspiel_in-major soft-synth soft-synth_quiet soft-synth_dance soft-synth_in-major synth-pluck synth-pluck_quiet synth-pluck_dance synth-pluck_in-major
- `story-time` Story Time / שעת סיפור; 80-92; major; none; 0.32; oboe, harp, cello; dreamy, warm, playful
  - staccato modal waltz flute flute_staccato flute_modal flute_waltz clarinet clarinet_staccato clarinet_modal clarinet_waltz celesta celesta_staccato celesta_modal celesta_waltz
- `family-outing` Family Outing / יום כיף משפחתי; 96-106; major; pop-straight; 0.56; glockenspiel, steel_guitar, finger_bass, kit_acoustic; bright, warm, playful
  - quiet groove latin old-piano old-piano_quiet old-piano_groove old-piano_latin marimba marimba_quiet marimba_groove marimba_latin trumpet trumpet_quiet trumpet_groove trumpet_latin

## Middle Eastern / מזרחי

- `cairo-cafe` Cairo Cafe / בית קפה בקהיר; 92-104; bayati; maqsum; 0.48; oud, eastern_violin, qanun, upright_bass, kit_darbuka; warm, nostalgic
  - in-rast on-wahda in-hijaz qanun qanun_in-rast qanun_on-wahda qanun_in-hijaz ney ney_in-rast ney_on-wahda ney_in-hijaz violin violin_in-rast violin_on-wahda violin_in-hijaz
- `court-samai` Court Samai / סמאעי מלכותי; 84-96; rast; samai-thaqil; 0.38; qanun, oud, eastern_strings, cello, kit_riq; elegant, soulful prayer
  - quiet in-suznak in-bayati violin violin_quiet violin_in-suznak violin_in-bayati ney ney_quiet ney_in-suznak ney_in-bayati oud oud_quiet oud_in-suznak oud_in-bayati
- `dusk-taqsim` Taqsim at Dusk / תקסים בין ערביים; 54-64; saba; rubato; 0.20; ney, cello, fretless_bass; wistful, soulful prayer, calm
  - slow-drum in-bayati in-hijaz oud oud_slow-drum oud_in-bayati oud_in-hijaz violin violin_slow-drum violin_in-bayati violin_in-hijaz qanun qanun_slow-drum qanun_in-bayati qanun_in-hijaz
- `open-desert` Open Desert / מדבר פתוח; 70-80; hijaz; wahda; 0.36; oud, drone, fretless_bass, kit_darbuka; mysterious, warm
  - on-maqsum quiet in-saba ney ney_on-maqsum ney_quiet ney_in-saba violin violin_on-maqsum violin_quiet violin_in-saba kemenche kemenche_on-maqsum kemenche_quiet kemenche_in-saba
- `levant-ballad` Levant Ballad / בלדה לבנטינית; 70-80; kurd; pop-halftime; 0.40; eastern_violin, grand_piano, string_ensemble, finger_bass, kit_darbuka; romantic, wistful
  - quiet on-maqsum nahawand oud oud_quiet oud_on-maqsum oud_nahawand ney ney_quiet ney_on-maqsum ney_nahawand voice voice_quiet voice_on-maqsum voice_nahawand
- `alexandria-nights` Alexandria Nights / לילות אלכסנדריה; 108-120; nahawand; tango; 0.48; eastern_violin, accordion, grand_piano, upright_bass; romantic, nostalgic, elegant
  - candlelit waltz hijaz-kar accordion accordion_candlelit accordion_waltz accordion_hijaz-kar qanun qanun_candlelit qanun_waltz qanun_hijaz-kar oud oud_candlelit oud_waltz oud_hijaz-kar
- `gulf-evening` Gulf Evening / ערב במפרץ; 88-98; husayni; khaliji; 0.52; oud, eastern_strings, qanun, fretless_bass, kit_darbuka; groovy, warm
  - slow in-sikah in-rast violin violin_slow violin_in-sikah violin_in-rast qanun qanun_slow qanun_in-sikah qanun_in-rast voice voice_slow voice_in-sikah voice_in-rast
- `village-dabke` Village Dabke / דבקה בכפר; 116-130; bayati; dabke; 0.74; buzuq, eastern_strings, fretless_bass, kit_darbuka; energetic, festive
  - on-malfuf in-sikah in-hijaz clarinet clarinet_on-malfuf clarinet_in-sikah clarinet_in-hijaz ney ney_on-malfuf ney_in-sikah ney_in-hijaz violin violin_on-malfuf violin_in-sikah violin_in-hijaz
- `bosphorus-ten` Bosphorus Ten / עשר על הבוספורוס; 144-160; husayni; curcuna; 0.56; saz, kemenche, qanun, fretless_bass, kit_riq; playful, warm
  - slow in-hijaz in-rast clarinet clarinet_slow clarinet_in-hijaz clarinet_in-rast kemenche kemenche_slow kemenche_in-hijaz kemenche_in-rast ney ney_slow ney_in-hijaz ney_in-rast
- `persian-garden` Persian Garden / גן פרסי; 138-154; bayati; slow-6-8; 0.40; santur, fretless_bass, kit_frame_drums; elegant, wistful
  - free-time in-husayni nahawand kemenche kemenche_free-time kemenche_in-husayni kemenche_nahawand ney ney_free-time ney_in-husayni ney_nahawand oud oud_free-time oud_in-husayni oud_nahawand
- `baladi-street` Baladi Street / בלאדי ברחוב; 96-108; bayati; baladi; 0.60; clarinet, eastern_strings, fretless_bass, kit_darbuka; groovy, energetic
  - slow on-saidi in-huzam violin violin_slow violin_on-saidi violin_in-huzam buzuq buzuq_slow buzuq_on-saidi buzuq_in-huzam ney ney_slow ney_on-saidi ney_in-huzam
- `upper-nile` Upper Nile / הנילוס העליון; 100-112; husayni; saidi; 0.62; kemenche, oud, fretless_bass, kit_davul; energetic, festive
  - quiet in-rast on-ayoub ney ney_quiet ney_in-rast ney_on-ayoub buzuq buzuq_quiet buzuq_in-rast buzuq_on-ayoub violin violin_quiet violin_in-rast violin_on-ayoub
- `shaded-courtyard` Shaded Courtyard / חצר מוצלת; 78-88; sikah; wahda; 0.36; qanun, ney, oud, upright_bass, kit_riq; warm, soulful prayer
  - in-huzam on-maqsum in-iraq oud oud_in-huzam oud_on-maqsum oud_in-iraq violin violin_in-huzam violin_on-maqsum violin_in-iraq voice voice_in-huzam voice_on-maqsum voice_in-iraq
- `aegean-nine` Aegean Nine / תשע על החוף; 138-154; nikriz; karsilama; 0.60; clarinet, saz, fretless_bass, kit_darbuka; playful, festive
  - slow nahawand hijaz-kar violin violin_slow violin_nahawand violin_hijaz-kar bouzouki bouzouki_slow bouzouki_nahawand bouzouki_hijaz-kar saz saz_slow saz_nahawand saz_hijaz-kar
- `lantern-lounge` Lantern Lounge / לאונג' הפנסים; 72-82; hijaz-kar; chiftetelli; 0.36; clarinet, eastern_strings, fretless_bass, kit_darbuka; mysterious, romantic
  - quiet on-maqsum in-hijaz oud oud_quiet oud_on-maqsum oud_in-hijaz kemenche kemenche_quiet kemenche_on-maqsum kemenche_in-hijaz qanun qanun_quiet qanun_on-maqsum qanun_in-hijaz
- `old-muwashah` Old Muwashah / מוואשח עתיק; 84-94; nahawand; masmoudi; 0.40; eastern_violin, oud, qanun, cello, kit_riq; elegant, nostalgic
  - on-samai in-rast in-hijaz ney ney_on-samai ney_in-rast ney_in-hijaz voice voice_on-samai voice_in-rast voice_in-hijaz oud oud_on-samai oud_in-rast oud_in-hijaz
- `mizrahi-pop` Mizrahi Pop / פופ מזרחי; 98-110; kurd; maqsum; 0.66; bouzouki, steel_guitar, string_ensemble, finger_bass, kit_darbuka; energetic, festive
  - evening on-malfuf hijaz-kar violin violin_evening violin_on-malfuf violin_hijaz-kar clarinet clarinet_evening clarinet_on-malfuf clarinet_hijaz-kar accordion accordion_evening accordion_on-malfuf accordion_hijaz-kar
- `jaffa-nights` Jaffa Nights / לילות יפו; 84-94; nahawand; rumba-bolero; 0.42; eastern_violin, nylon_guitar, upright_bass, kit_darbuka; romantic, wistful, nostalgic
  - quiet in-kurd lively bouzouki bouzouki_quiet bouzouki_in-kurd bouzouki_lively accordion accordion_quiet accordion_in-kurd accordion_lively qanun qanun_quiet qanun_in-kurd qanun_lively
- `whirling-ney` Whirling Ney / ניי מסתחרר; 80-90; husayni; ayoub; 0.42; ney, drone, fretless_bass, kit_frame_drums; soulful prayer, mysterious
  - free-time in-saba in-rast kemenche kemenche_free-time kemenche_in-saba kemenche_in-rast choir choir_free-time choir_in-saba choir_in-rast oud oud_free-time oud_in-saba oud_in-rast
- `wedding-zaffa` Wedding Zaffa / תהלוכת חתונה; 108-122; ajam; malfuf; 0.74; eastern_strings, qanun, finger_bass, kit_darbuka; festive, bright, energetic
  - marching on-saidi nahawand trumpet trumpet_marching trumpet_on-saidi trumpet_nahawand clarinet clarinet_marching clarinet_on-saidi clarinet_nahawand accordion accordion_marching accordion_on-saidi accordion_nahawand
- `baghdad-evening` Baghdad Evening / ערב בבגדד; 120-134; iraq; curcuna; 0.42; santur, kemenche, oud, upright_bass, kit_riq; nostalgic, wistful
  - free-time in-huzam in-husayni kemenche kemenche_free-time kemenche_in-huzam kemenche_in-husayni oud oud_free-time oud_in-huzam oud_in-husayni voice voice_free-time voice_in-huzam voice_in-husayni
- `damascus-yard` Damascus Yard / חצר דמשקאית; 84-94; suznak; maqsum; 0.44; oud, qanun, eastern_strings, upright_bass, kit_riq; warm, elegant
  - quiet in-rast in-sikah violin violin_quiet violin_in-rast violin_in-sikah qanun qanun_quiet qanun_in-rast qanun_in-sikah buzuq buzuq_quiet buzuq_in-rast buzuq_in-sikah
- `marrakesh-market` Marrakesh Market / שוק במרקש; 126-142; minor-pentatonic; afro-6-8; 0.58; oud, buzuq, fretless_bass, kit_frame_drums; groovy, mysterious
  - slow electronic in-bayati voice voice_slow voice_electronic voice_in-bayati violin violin_slow violin_electronic violin_in-bayati ney ney_slow ney_electronic ney_in-bayati
- `dune-electronica` Dune Electronica / אלקטרוניקה בדיונות; 96-106; hijaz; downtempo; 0.50; ney, warm_pad, sub_bass, kit_electronic, kit_darbuka; mysterious, groovy
  - dance in-bayati deep oud oud_dance oud_in-bayati oud_deep violin violin_dance violin_in-bayati violin_deep qanun qanun_dance qanun_in-bayati qanun_deep

## Hasidic and Jewish / חסידי ויהודי

- `dveykus-nigun` Dveykus Nigun / ניגון דבקות; 56-66; minor; rubato; 0.22; viola, string_ensemble, cello; soulful prayer, calm, wistful
  - in-freygish walking waltz violin violin_in-freygish violin_walking violin_waltz clarinet clarinet_in-freygish clarinet_walking clarinet_waltz cello cello_in-freygish cello_walking cello_waltz
- `tish-nigun` Tish Nigun / ניגון של טיש; 84-96; minor; nigun-walk; 0.42; cello, accordion, upright_bass, kit_frame_drums; soulful prayer, warm
  - slow in-freygish in-major clarinet clarinet_slow clarinet_in-freygish clarinet_in-major violin violin_slow violin_in-freygish violin_in-major accordion accordion_slow accordion_in-freygish accordion_in-major
- `hasidic-dance` Hasidic Dance / ריקוד חסידי; 126-140; harmonic-minor; hasidic-dance; 0.80; klezmer_clarinet, trumpet, accordion, finger_bass, kit_acoustic; festive, energetic
  - in-freygish in-major quiet violin violin_in-freygish violin_in-major violin_quiet trumpet trumpet_in-freygish trumpet_in-major trumpet_quiet choir choir_in-freygish choir_in-major choir_quiet
- `bulgar` Bulgar / בולגר; 144-160; ahava-raba; bulgar; 0.74; klezmer_clarinet, accordion, tuba, kit_acoustic; festive, playful, energetic
  - slow in-mi-sheberach in-major violin violin_slow violin_in-mi-sheberach violin_in-major trumpet trumpet_slow trumpet_in-mi-sheberach trumpet_in-major mandolin mandolin_slow mandolin_in-mi-sheberach mandolin_in-major
- `hasidic-waltz` Hasidic Waltz / ואלס חסידי; 96-110; harmonic-minor; hasidic-waltz; 0.42; violin, klezmer_clarinet, grand_piano, upright_bass; soulful prayer, romantic
  - slow in-major in-freygish clarinet clarinet_slow clarinet_in-major clarinet_in-freygish choir choir_slow choir_in-major choir_in-freygish cello cello_slow cello_in-major cello_in-freygish
- `old-hora` Old-Time Hora / הורה של פעם; 120-134; minor; hora; 0.70; accordion, steel_guitar, upright_bass, kit_darbuka; festive, nostalgic, energetic
  - slow in-dorian in-freygish recorder recorder_slow recorder_in-dorian recorder_in-freygish clarinet clarinet_slow clarinet_in-dorian clarinet_in-freygish mandolin mandolin_slow mandolin_in-dorian mandolin_in-freygish
- `shabbat-table` Shabbat Table / שולחן שבת; 74-86; major; none; 0.26; flute, nylon_guitar, upright_bass; warm, calm, soulful prayer
  - waltz in-minor sunny violin violin_waltz violin_in-minor violin_sunny voice voice_waltz voice_in-minor voice_sunny clarinet clarinet_waltz clarinet_in-minor clarinet_sunny
- `klezmer-sigh` Klezmer Sigh / אנחה כליזמרית; 58-68; mi-sheberach; rubato; 0.26; klezmer_clarinet, accordion, upright_bass; wistful, soulful prayer, nostalgic
  - in-freygish waltz in-minor violin violin_in-freygish violin_waltz violin_in-minor cello cello_in-freygish cello_waltz cello_in-minor muted-trumpet muted-trumpet_in-freygish muted-trumpet_waltz muted-trumpet_in-minor
- `wedding-joy` Wedding Joy / שמחת חתונה; 126-136; minor; disco; 0.86; brass_section, clean_electric, string_ensemble, finger_bass, kit_acoustic; festive, energetic
  - half-time in-major two-step clarinet clarinet_half-time clarinet_in-major clarinet_two-step synth synth_half-time synth_in-major synth_two-step violin violin_half-time violin_in-major violin_two-step
- `chuppah-walk` Chuppah Walk / בדרך לחופה; 62-72; major; none; 0.28; violin, grand_piano, string_ensemble, cello; romantic, soulful prayer, elegant
  - waltz in-minor variations flute flute_waltz flute_in-minor flute_variations clarinet clarinet_waltz clarinet_in-minor clarinet_variations guitar guitar_waltz guitar_in-minor guitar_variations
- `klezmer-set` Klezmer Set / מעגל כליזמרי; 108-120; minor; klezmer-sher; 0.62; violin, klezmer_clarinet, accordion, upright_bass; playful, nostalgic
  - lively in-mi-sheberach in-freygish clarinet clarinet_lively clarinet_in-mi-sheberach clarinet_in-freygish mandolin mandolin_lively mandolin_in-mi-sheberach mandolin_in-freygish flute flute_lively flute_in-mi-sheberach flute_in-freygish
- `doina` Doina / דוינה; 60-70; mi-sheberach; rubato; 0.28; klezmer_clarinet, string_ensemble, upright_bass; wistful, mysterious
  - in-freygish lively in-minor violin violin_in-freygish violin_lively violin_in-minor pan-flute pan-flute_in-freygish pan-flute_lively pan-flute_in-minor accordion accordion_in-freygish accordion_lively accordion_in-minor
- `yemenite-song` Yemenite Song / זמר תימני; 100-112; husayni; yemenite-step; 0.58; ney, oud, fretless_bass, kit_frame_drums; festive, groovy
  - slow in-bayati in-hijaz voice voice_slow voice_in-bayati voice_in-hijaz oud oud_slow oud_in-bayati oud_in-hijaz violin violin_slow violin_in-bayati violin_in-hijaz
- `yeshiva-march` Yeshiva March / מרש ישיבתי; 108-120; major; march; 0.64; trumpet, trombone, accordion, tuba, kit_acoustic; festive, bright
  - quiet in-minor lively choir choir_quiet choir_in-minor choir_lively clarinet clarinet_quiet clarinet_in-minor clarinet_lively flute flute_quiet flute_in-minor flute_lively
- `hasidic-pop` Hasidic Pop / פופ חסידי; 98-108; minor; pop-straight; 0.58; clean_electric, grand_piano, string_ensemble, finger_bass, kit_acoustic; warm, energetic
  - slow in-major dance violin violin_slow violin_in-major violin_dance voice voice_slow voice_in-major voice_dance clarinet clarinet_slow clarinet_in-major clarinet_dance
- `havdalah-glow` Havdalah Glow / אור של הבדלה; 64-74; magen-avot; none; 0.20; nylon_guitar, warm_pad, upright_bass; calm, soulful prayer, wistful
  - in-major walking waltz flute flute_in-major flute_walking flute_waltz cello cello_in-major cello_walking cello_waltz voice voice_in-major voice_walking voice_waltz
- `melave-malka` Melave Malka / מלווה מלכה; 96-108; adonai-malach; nigun-walk; 0.50; klezmer_clarinet, steel_guitar, upright_bass, kit_cajon; warm, festive
  - quiet lively in-minor violin violin_quiet violin_lively violin_in-minor mandolin mandolin_quiet mandolin_lively mandolin_in-minor accordion accordion_quiet accordion_lively accordion_in-minor
- `cantors-prayer` Cantor's Prayer / תפילת חזן; 52-62; ahava-raba; rubato; 0.26; viola, string_ensemble, cello; soulful prayer, wistful
  - in-magen-avot in-malach walking cello cello_in-magen-avot cello_in-malach cello_walking violin violin_in-magen-avot violin_in-malach violin_walking clarinet clarinet_in-magen-avot clarinet_in-malach clarinet_walking
- `sephardi-piyut` Sephardi Piyut / פיוט ספרדי; 76-86; hijaz; wahda; 0.38; eastern_violin, ney, qanun, upright_bass, kit_frame_drums; soulful prayer, warm
  - in-sikah in-rast in-bayati oud oud_in-sikah oud_in-rast oud_in-bayati violin violin_in-sikah violin_in-rast violin_in-bayati ney ney_in-sikah ney_in-rast ney_in-bayati
- `sephardi-romance` Sephardi Romance / רומנסה ספרדית; 126-140; phrygian-dominant; slow-6-8; 0.34; cello, nylon_guitar, upright_bass, kit_frame_drums; romantic, nostalgic
  - free-time in-minor lively oud oud_free-time oud_in-minor oud_lively violin violin_free-time violin_in-minor violin_lively flute flute_free-time flute_in-minor flute_lively
- `judaica-shop` Judaica Shop / חנות יודאיקה; 78-88; minor; soft-backbeat; 0.32; klezmer_clarinet, nylon_guitar, acoustic_bass, kit_soft_perc; calm, warm
  - in-major waltz quiet violin violin_in-major violin_waltz violin_quiet flute flute_in-major flute_waltz flute_quiet cello cello_in-major cello_waltz cello_quiet
- `shtetl-evening` Shtetl Evening / ערב בשטעטל; 92-104; harmonic-minor; hora; 0.52; violin, accordion, upright_bass; nostalgic, warm
  - slow in-freygish lively clarinet clarinet_slow clarinet_in-freygish clarinet_lively trombone trombone_slow trombone_in-freygish trombone_lively mandolin mandolin_slow mandolin_in-freygish mandolin_lively
- `jerusalem-stone` Jerusalem Stone / אבן ירושלמית; 70-80; minor; frame-drum-slow; 0.32; oud, string_ensemble, upright_bass, kit_frame_drums; soulful prayer, mysterious, calm
  - quiet in-freygish lively violin violin_quiet violin_in-freygish violin_lively choir choir_quiet choir_in-freygish choir_lively flute flute_quiet flute_in-freygish flute_lively
- `yiddish-theatre` Yiddish Theatre / תיאטרון יידיש; 112-124; harmonic-minor; tango; 0.48; violin, accordion, grand_piano, upright_bass; romantic, nostalgic, wistful
  - slow waltz in-freygish clarinet clarinet_slow clarinet_waltz clarinet_in-freygish accordion accordion_slow accordion_waltz accordion_in-freygish cello cello_slow cello_waltz cello_in-freygish

## Mediterranean / ים תיכוני

- `greek-islands` Greek Islands / איי יוון; 112-126; major; syrtos; 0.64; bouzouki, steel_guitar, acoustic_bass, kit_frame_drums; festive, bright
  - slow in-minor on-seven-eight violin violin_slow violin_in-minor violin_on-seven-eight clarinet clarinet_slow clarinet_in-minor clarinet_on-seven-eight accordion accordion_slow accordion_in-minor accordion_on-seven-eight
- `taverna` Taverna / טברנה; 92-104; harmonic-minor; hasapiko; 0.50; bouzouki, accordion, steel_guitar, upright_bass; warm, nostalgic
  - quiet lively in-hitzaz accordion accordion_quiet accordion_lively accordion_in-hitzaz violin violin_quiet violin_lively violin_in-hitzaz guitar guitar_quiet guitar_lively guitar_in-hitzaz
- `port-blues` Port Blues / בלוז של נמל; 76-88; phrygian-dominant; zeibekiko; 0.40; bouzouki, steel_guitar, upright_bass; wistful, nostalgic, mysterious
  - in-minor lively quiet clarinet clarinet_in-minor clarinet_lively clarinet_quiet violin violin_in-minor violin_lively violin_quiet accordion accordion_in-minor accordion_lively accordion_quiet
- `lisbon-longing` Lisbon Longing / געגוע לליסבון; 72-84; harmonic-minor; none; 0.30; choir_oo, steel_guitar, acoustic_bass; wistful, romantic
  - in-major waltz latin mandolin mandolin_in-major mandolin_waltz mandolin_latin cello cello_in-major cello_waltz cello_latin accordion accordion_in-major accordion_waltz accordion_latin
- `tarantella` Tarantella / טרנטלה; 176-198; harmonic-minor; tarantella; 0.80; mandolin, steel_guitar, acoustic_bass, kit_frame_drums; festive, energetic, playful
  - in-major slow variations accordion accordion_in-major accordion_slow accordion_variations violin violin_in-major violin_slow violin_variations clarinet clarinet_in-major clarinet_slow clarinet_variations
- `beach-rumba` Beach Rumba / רומבה על החוף; 112-124; minor; rumba-flamenca; 0.70; nylon_guitar, steel_guitar, finger_bass, kit_cajon; energetic, festive, bright
  - evening in-major dance violin violin_evening violin_in-major violin_dance trumpet trumpet_evening trumpet_in-major trumpet_dance accordion accordion_evening accordion_in-major accordion_dance
- `buleria-night` Buleria Night / לילה של בולריה; 176-198; phrygian; buleria; 0.66; nylon_guitar, fretless_bass, kit_cajon; energetic, mysterious
  - in-spanish-mode free-time slow flute flute_in-spanish-mode flute_free-time flute_slow cello cello_in-spanish-mode cello_free-time cello_slow voice voice_in-spanish-mode voice_free-time voice_slow
- `andalusian-patio` Andalusian Patio / פטיו אנדלוסי; 78-90; phrygian; none; 0.32; nylon_guitar; romantic, warm, calm
  - night in-major on-rumba flute flute_night flute_in-major flute_on-rumba violin violin_night violin_in-major violin_on-rumba oboe oboe_night oboe_in-major oboe_on-rumba
- `napoli-window` Napoli Window / חלון בנאפולי; 82-94; melodic-minor; rumba-bolero; 0.36; mandolin, nylon_guitar, upright_bass; romantic, nostalgic
  - in-major waltz slow accordion accordion_in-major accordion_waltz accordion_slow voice voice_in-major voice_waltz voice_slow clarinet clarinet_in-major clarinet_waltz clarinet_slow
- `tel-aviv-shore` Tel Aviv Shore / חוף תל אביב; 92-102; minor; soft-backbeat; 0.52; nylon_guitar, steel_guitar, finger_bass, kit_darbuka; warm, bright
  - in-major dance evening bouzouki bouzouki_in-major bouzouki_dance bouzouki_evening accordion accordion_in-major accordion_dance accordion_evening flute flute_in-major flute_dance flute_evening
- `balkan-wind` Balkan Wind / רוח בלקנית; 126-142; harmonic-minor; kalamatiano; 0.74; clarinet, trumpet, accordion, tuba, kit_davul; festive, energetic
  - slow in-double-harmonic marching trumpet trumpet_slow trumpet_in-double-harmonic trumpet_marching violin violin_slow violin_in-double-harmonic violin_marching brass brass_slow brass_in-double-harmonic brass_marching
- `olive-grove` Olive Grove / כרם זיתים; 74-84; dorian; frame-drum-slow; 0.26; mandolin, nylon_guitar, acoustic_bass, kit_frame_drums; calm, warm
  - sunny free-time in-six flute flute_sunny flute_free-time flute_in-six bouzouki bouzouki_sunny bouzouki_free-time bouzouki_in-six clarinet clarinet_sunny clarinet_free-time clarinet_in-six

## Jazz / ג'אז

- `cool-brushes` Cool Brushes / ג'אז במברשות; 116-132; major; swing; 0.42; alto_sax, jazz_guitar, upright_bass, kit_brush; elegant, groovy
  - candlelit in-minor latin muted-trumpet muted-trumpet_candlelit muted-trumpet_in-minor muted-trumpet_latin tenor-sax tenor-sax_candlelit tenor-sax_in-minor tenor-sax_latin flugelhorn flugelhorn_candlelit flugelhorn_in-minor flugelhorn_latin
- `vibes-quartet` Vibes Quartet / רביעיית ויברפון; 138-156; major; swing; 0.52; vibraphone, grand_piano, upright_bass, kit_acoustic; groovy, bright
  - waltz evening in-minor jazz-guitar jazz-guitar_waltz jazz-guitar_evening jazz-guitar_in-minor clarinet clarinet_waltz clarinet_evening clarinet_in-minor piano piano_waltz piano_evening piano_in-minor
- `bebop-corner` Bebop Corner / פינת ביבופ; 184-208; mixolydian; swing; 0.74; alto_sax, trumpet, grand_piano, upright_bass, kit_acoustic; energetic, groovy
  - bluesy latin evening trumpet trumpet_bluesy trumpet_latin trumpet_evening jazz-guitar jazz-guitar_bluesy jazz-guitar_latin jazz-guitar_evening piano piano_bluesy piano_latin piano_evening
- `modal-blue` Modal Blue / כחול מודאלי; 124-138; dorian; swing; 0.40; trumpet_muted, tenor_sax, grand_piano, upright_bass, kit_brush; mysterious, elegant
  - in-six night in-phrygian soprano-sax soprano-sax_in-six soprano-sax_night soprano-sax_in-phrygian piano piano_in-six piano_night piano_in-phrygian flute flute_in-six flute_night flute_in-phrygian
- `blue-ballad` Blue Ballad / בלדה כחולה; 56-66; major; swing-ballad; 0.22; tenor_sax, grand_piano, upright_bass, kit_brush; romantic, calm, wistful
  - in-minor latin free-time flugelhorn flugelhorn_in-minor flugelhorn_latin flugelhorn_free-time piano piano_in-minor piano_latin piano_free-time jazz-guitar jazz-guitar_in-minor jazz-guitar_latin jazz-guitar_free-time
- `stride-parlour` Stride Parlour / סטרייד בסלון; 132-150; major; none; 0.60; upright_piano; playful, nostalgic
  - slow waltz in-minor clarinet clarinet_slow clarinet_waltz clarinet_in-minor banjo banjo_slow banjo_waltz banjo_in-minor muted-trumpet muted-trumpet_slow muted-trumpet_waltz muted-trumpet_in-minor
- `new-orleans` New Orleans / ניו אורלינס; 118-134; major; shuffle; 0.70; trumpet, clarinet, banjo, tuba, kit_acoustic; festive, nostalgic, playful
  - slow marching in-minor clarinet clarinet_slow clarinet_marching clarinet_in-minor trombone trombone_slow trombone_marching trombone_in-minor soprano-sax soprano-sax_slow soprano-sax_marching soprano-sax_in-minor
- `jazz-waltz` Jazz Waltz / ואלס ג'אז; 138-156; lydian; jazz-waltz; 0.44; grand_piano, upright_bass, kit_brush; elegant, romantic
  - slow in-minor lively flute flute_slow flute_in-minor flute_lively soprano-sax soprano-sax_slow soprano-sax_in-minor soprano-sax_lively vibraphone vibraphone_slow vibraphone_in-minor vibraphone_lively
- `latin-quarter` Latin Quarter / הרובע הלטיני; 92-104; melodic-minor; son-clave; 0.66; trumpet, grand_piano, upright_bass, kit_latin; groovy, energetic
  - quiet modal lively flute flute_quiet flute_modal flute_lively tenor-sax tenor-sax_quiet tenor-sax_modal tenor-sax_lively vibraphone vibraphone_quiet vibraphone_modal vibraphone_lively
- `organ-trio` Organ Trio / טריו אורגן; 108-122; blues; shuffle; 0.62; organ_jazz, jazz_guitar, finger_bass, kit_acoustic; groovy, energetic
  - groove slow modal jazz-guitar jazz-guitar_groove jazz-guitar_slow jazz-guitar_modal tenor-sax tenor-sax_groove tenor-sax_slow tenor-sax_modal flute flute_groove flute_slow flute_modal
- `ballroom-swing` Ballroom Swing / סווינג של נשפים; 146-162; major; swing; 0.72; brass_section, clarinet, grand_piano, upright_bass, kit_acoustic; festive, nostalgic, energetic
  - evening bluesy latin clarinet clarinet_evening clarinet_bluesy clarinet_latin tenor-sax tenor-sax_evening tenor-sax_bluesy tenor-sax_latin trombone trombone_evening trombone_bluesy trombone_latin
- `jazz-duo` Jazz Duo / ג'אז בשניים; 98-112; major; none; 0.32; jazz_guitar; calm, elegant, warm
  - slow in-minor waltz guitar guitar_slow guitar_in-minor guitar_waltz clarinet clarinet_slow clarinet_in-minor clarinet_waltz flugelhorn flugelhorn_slow flugelhorn_in-minor flugelhorn_waltz
- `noir-alley` Noir Alley / סמטה אפלה; 70-80; harmonic-minor; swing-ballad; 0.32; trumpet_muted, vibraphone, upright_bass, kit_brush; mysterious, nostalgic
  - latin groove modal clarinet clarinet_latin clarinet_groove clarinet_modal tenor-sax tenor-sax_latin tenor-sax_groove tenor-sax_modal jazz-guitar jazz-guitar_latin jazz-guitar_groove jazz-guitar_modal

## Classical / קלאסי

- `three-still-pieces` Three Still Pieces / שלוש פיסות שקט; 66-76; lydian; none-3; 0.16; grand_piano; calm, wistful, elegant
  - in-minor flowing waltz oboe oboe_in-minor oboe_flowing oboe_waltz flute flute_in-minor flute_flowing flute_waltz cello cello_in-minor cello_flowing cello_waltz
- `string-quartet` String Quartet / רביעיית מיתרים; 108-122; major; none; 0.46; violin, viola, cello; elegant, bright
  - slow in-minor staccato clarinet clarinet_slow clarinet_in-minor clarinet_staccato flute flute_slow flute_in-minor flute_staccato oboe oboe_slow oboe_in-minor oboe_staccato
- `harpsichord-suite` Harpsichord Suite / סוויטה לצ'מבלו; 98-112; harmonic-minor; none; 0.46; harpsichord, cello; elegant, focus
  - waltz in-major slow violin violin_waltz violin_in-major violin_slow recorder recorder_waltz recorder_in-major recorder_slow oboe oboe_waltz oboe_in-major oboe_slow
- `vienna-waltz` Vienna Waltz / ואלס וינאי; 156-174; major; waltz; 0.58; violin, flute, string_ensemble, upright_bass; elegant, festive, romantic
  - candlelit in-minor staccato clarinet clarinet_candlelit clarinet_in-minor clarinet_staccato piano piano_candlelit piano_in-minor piano_staccato horn horn_candlelit horn_in-minor horn_staccato
- `nocturne` Nocturne / נוקטורן; 58-68; major; none; 0.24; grand_piano; romantic, dreamy, elegant
  - in-minor in-six variations cello cello_in-minor cello_in-six cello_variations violin violin_in-minor violin_in-six violin_variations clarinet clarinet_in-minor clarinet_in-six clarinet_variations
- `light-on-water` Light on Water / אור על המים; 70-82; whole-tone; none; 0.28; grand_piano; dreamy, elegant
  - in-major modal slow flute flute_in-major flute_modal flute_slow harp harp_in-major harp_modal harp_slow viola viola_in-major viola_modal viola_slow
- `baroque-sonata` Baroque Sonata / סונטה בארוקית; 80-92; major; none; 0.36; flute, harpsichord, cello; elegant, bright
  - lively in-minor in-six oboe oboe_lively oboe_in-minor oboe_in-six violin violin_lively violin_in-minor violin_in-six recorder recorder_lively recorder_in-minor recorder_in-six
- `solo-suite` Solo Suite / סוויטה לכלי יחיד; 72-84; major; none; 0.30; cello; calm, elegant, focus
  - in-minor lively slow viola viola_in-minor viola_lively viola_slow violin violin_in-minor violin_lively violin_slow clarinet clarinet_in-minor clarinet_lively clarinet_slow
- `palace-minuet` Palace Minuet / מינואט בארמון; 112-126; major; none-3; 0.42; oboe, violin, harpsichord, bassoon; elegant, playful
  - in-minor quiet variations violin violin_in-minor violin_quiet violin_variations flute flute_in-minor flute_quiet flute_variations piano piano_in-minor piano_quiet piano_variations
- `chapel-voices` Chapel Voices / קולות בקפלה; 60-70; dorian; none; 0.20; choir_ah, choir_oo, cello; soulful prayer, calm
  - in-major modal flowing voice voice_in-major voice_modal voice_flowing choir choir_in-major choir_modal choir_flowing recorder recorder_in-major recorder_modal recorder_flowing
- `guitar-study` Guitar Study / אטיוד לגיטרה; 84-96; minor; none; 0.32; nylon_guitar; romantic, focus
  - in-major quiet waltz flute flute_in-major flute_quiet flute_waltz violin violin_in-major violin_quiet violin_waltz voice voice_in-major voice_quiet voice_waltz
- `wind-serenade` Wind Serenade / סרנדה לכלי נשיפה; 98-110; major; none; 0.44; clarinet, oboe, french_horn, bassoon; bright, elegant, playful
  - waltz slow marching flute flute_waltz flute_slow flute_marching oboe oboe_waltz oboe_slow oboe_marching horn horn_waltz horn_slow horn_marching
- `chamber-pulse` Chamber Pulse / דופק קאמרי; 118-130; minor; none; 0.46; grand_piano, string_ensemble, cello; focus, dreamy
  - in-major slow in-six violin violin_in-major violin_slow violin_in-six vibraphone vibraphone_in-major vibraphone_slow vibraphone_in-six clarinet clarinet_in-major clarinet_slow clarinet_in-six

## Lo-fi / לו-פיי

- `rainy-window` Rainy Window / חלון וגשם; 72-82; major; lofi-swung; 0.28; felt_piano, rhodes, finger_bass, kit_lofi; calm, focus, nostalgic
  - in-minor quiet latin jazz-guitar jazz-guitar_in-minor jazz-guitar_quiet jazz-guitar_latin clarinet clarinet_in-minor clarinet_quiet clarinet_latin vibraphone vibraphone_in-minor vibraphone_quiet vibraphone_latin
- `study-hall` Study Hall / ספרייה בלילה; 78-88; dorian; hiphop-chill; 0.34; rhodes, jazz_guitar, upright_bass, kit_lofi; focus, calm
  - in-major slow in-six flute flute_in-major flute_slow flute_in-six alto-sax alto-sax_in-major alto-sax_slow alto-sax_in-six felt-piano felt-piano_in-major felt-piano_slow felt-piano_in-six
- `tape-jazz` Tape Jazz / ג'אז על קלטת; 80-90; major; lofi-swung; 0.36; trumpet_muted, upright_piano, upright_bass, kit_lofi; nostalgic, warm
  - night waltz bluesy tenor-sax tenor-sax_night tenor-sax_waltz tenor-sax_bluesy vibraphone vibraphone_night vibraphone_waltz vibraphone_bluesy jazz-guitar jazz-guitar_night jazz-guitar_waltz jazz-guitar_bluesy
- `bedroom-guitar` Bedroom Guitar / גיטרה בחדר; 74-84; major; lofi-swung; 0.28; clean_electric, nylon_guitar, finger_bass, kit_lofi; calm, warm, dreamy
  - in-minor quiet lively voice voice_in-minor voice_quiet voice_lively glockenspiel glockenspiel_in-minor glockenspiel_quiet glockenspiel_lively e-piano e-piano_in-minor e-piano_quiet e-piano_lively
- `vinyl-soul` Vinyl Soul / סול מתקליט; 82-92; mixolydian; hiphop-chill; 0.44; wurli, string_ensemble, finger_bass, kit_lofi; groovy, nostalgic, warm
  - in-minor night lively brass brass_in-minor brass_night brass_lively organ organ_in-minor organ_night organ_lively voice voice_in-minor voice_night voice_lively
- `tokyo-train` Tokyo Night Train / רכבת לילה בטוקיו; 84-94; minor-pentatonic; lofi-swung; 0.36; koto, rhodes, sub_bass, kit_lofi; dreamy, nostalgic
  - quiet in-major lively soft-synth soft-synth_quiet soft-synth_in-major soft-synth_lively music-box music-box_quiet music-box_in-major music-box_lively shakuhachi shakuhachi_quiet shakuhachi_in-major shakuhachi_lively
- `sunday-loop` Sunday Loop / לופ של שבת; 68-78; lydian; lofi-swung; 0.26; vibraphone, felt_piano, upright_bass, kit_lofi; calm, warm, bright
  - rainy-day waltz groove kalimba kalimba_rainy-day kalimba_waltz kalimba_groove flugelhorn flugelhorn_rainy-day flugelhorn_waltz flugelhorn_groove guitar guitar_rainy-day guitar_waltz guitar_groove
- `levant-lofi` Levant Lo-fi / לו-פיי מזרחי; 76-86; bayati; hiphop-chill; 0.36; oud, warm_pad, sub_bass, kit_lofi; groovy, mysterious, nostalgic
  - in-hijaz in-rast night ney ney_in-hijaz ney_in-rast ney_night qanun qanun_in-hijaz qanun_in-rast qanun_night violin violin_in-hijaz violin_in-rast violin_night
- `cloud-beats` Cloud Beats / ביטים בעננים; 70-80; lydian; triphop; 0.22; soft_lead, warm_pad, sub_bass, kit_lofi; dreamy, calm
  - in-minor flowing lively harp harp_in-minor harp_flowing harp_lively soft-choir soft-choir_in-minor soft-choir_flowing soft-choir_lively celesta celesta_in-minor celesta_flowing celesta_lively
- `corner-store` Corner Store / המכולת בשכונה; 88-98; major; hiphop-chill; 0.44; marimba, wurli, finger_bass, kit_lofi; groovy, playful, warm
  - evening latin in-minor whistle whistle_evening whistle_latin whistle_in-minor e-guitar e-guitar_evening e-guitar_latin e-guitar_in-minor pizzicato pizzicato_evening pizzicato_latin pizzicato_in-minor

## Electronic / אלקטרוני

- `soft-house` Soft House / האוס רך; 116-122; dorian; deep-house; 0.56; choir_oo, rhodes, warm_pad, synth_bass, kit_house; groovy, warm
  - evening latin in-major vibraphone vibraphone_evening vibraphone_latin vibraphone_in-major flute flute_evening flute_latin flute_in-major e-guitar e-guitar_evening e-guitar_latin e-guitar_in-major
- `night-drive` Night Drive / נסיעת לילה; 88-98; minor; synthwave; 0.58; synth_lead, analog_pad, synth_bass, kit_electronic; nostalgic, energetic
  - lively dreamy in-major soprano-sax soprano-sax_lively soprano-sax_dreamy soprano-sax_in-major e-guitar e-guitar_lively e-guitar_dreamy e-guitar_in-major soft-synth soft-synth_lively soft-synth_dreamy soft-synth_in-major
- `slow-circuit` Slow Circuit / מעגל איטי; 86-96; minor; downtempo; 0.38; synth_pluck, analog_pad, sub_bass, kit_electronic; dreamy, focus
  - in-major quiet lively felt-piano felt-piano_in-major felt-piano_quiet felt-piano_lively cello cello_in-major cello_quiet cello_lively kalimba kalimba_in-major kalimba_quiet kalimba_lively
- `glow` Glow / זוהר; 58-68; major; none; 0.14; glockenspiel, analog_pad, glass_pad, sub_bass; dreamy, calm
  - in-minor flowing slow-build voice voice_in-minor voice_flowing voice_slow-build e-guitar e-guitar_in-minor e-guitar_flowing e-guitar_slow-build e-piano e-piano_in-minor e-piano_flowing e-piano_slow-build
- `broken-beat` Broken Beat / ביט שבור; 112-124; dorian; breakbeat-soft; 0.58; rhodes, analog_pad, synth_bass, kit_electronic; groovy, energetic
  - half-time latin in-major flute flute_half-time flute_latin flute_in-major trumpet trumpet_half-time trumpet_latin trumpet_in-major vibraphone vibraphone_half-time vibraphone_latin vibraphone_in-major
- `mirror-ball` Mirror Ball / כדור מראות; 116-124; minor; disco; 0.76; string_ensemble, grand_piano, finger_bass, kit_acoustic; festive, energetic, nostalgic
  - evening in-major groove brass brass_evening brass_in-major brass_groove soft-synth soft-synth_evening soft-synth_in-major soft-synth_groove flute flute_evening flute_in-major flute_groove
- `tribal-dusk` Tribal Dusk / תופים בשקיעה; 112-118; phrygian; deep-house; 0.56; kalimba, drone, sub_bass, kit_house, kit_frame_drums; mysterious, groovy
  - evening afro in-minor duduk duduk_evening duduk_afro duduk_in-minor voice voice_evening voice_afro voice_in-minor handpan handpan_evening handpan_afro handpan_in-minor
- `quiet-machine` Quiet Machine / מכונה שקטה; 118-124; minor; house; 0.52; synth_pluck, glass_pad, sub_bass, kit_house; focus, mysterious
  - deep in-major lively marimba marimba_deep marimba_in-major marimba_lively soft-synth soft-synth_deep soft-synth_in-major soft-synth_lively vibraphone vibraphone_deep vibraphone_in-major vibraphone_lively
- `tropical-air` Tropical Air / אוויר טרופי; 104-112; major; house; 0.60; marimba, synth_pluck, warm_pad, synth_bass, kit_house; bright, energetic
  - evening latin in-minor pan-flute pan-flute_evening pan-flute_latin pan-flute_in-minor steel-pan steel-pan_evening steel-pan_latin steel-pan_in-minor alto-sax alto-sax_evening alto-sax_latin alto-sax_in-minor
- `piano-lift` Piano Lift / פסנתר על הרחבה; 118-126; major; house; 0.74; grand_piano, synth_bass, kit_house; energetic, festive, bright
  - in-minor quiet groove choir choir_in-minor choir_quiet choir_groove organ organ_in-minor organ_quiet organ_groove brass brass_in-minor brass_quiet brass_groove
- `dub-lounge` Dub Lounge / לאונג' דאב; 70-80; minor; reggae-one-drop; 0.40; soft_lead, organ_jazz, sub_bass, kit_electronic; groovy, calm
  - lively in-major deep trombone trombone_lively trombone_in-major trombone_deep flute flute_lively flute_in-major flute_deep trumpet trumpet_lively trumpet_in-major trumpet_deep
- `orbit` Orbit / מסלול; 80-90; minor; pop-halftime; 0.46; synth_lead, synth_pluck, analog_pad, synth_bass, kit_electronic; dreamy, mysterious
  - in-major quiet lively cello cello_in-major cello_quiet cello_lively choir choir_in-major choir_quiet choir_lively piano piano_in-major piano_quiet piano_lively

## Acoustic / אקוסטי

- `back-porch` Back Porch / מרפסת אחורית; 116-130; major; train; 0.68; banjo, violin, steel_guitar, upright_bass; energetic, bright, playful
  - evening waltz modal violin violin_evening violin_waltz violin_modal mandolin mandolin_evening mandolin_waltz mandolin_modal guitar guitar_evening guitar_waltz guitar_modal
- `slow-river` Slow River / נהר איטי; 72-82; major; soft-backbeat; 0.28; steel_guitar, acoustic_bass, kit_soft_perc; calm, warm, wistful
  - in-minor in-six sunny cello cello_in-minor cello_in-six cello_sunny voice voice_in-minor voice_in-six voice_sunny whistle whistle_in-minor whistle_in-six whistle_sunny
- `campfire` Campfire / מדורה; 92-104; major; folk-stomp; 0.48; choir_oo, steel_guitar, acoustic_bass, kit_cajon; warm, nostalgic
  - quiet in-minor lively clarinet clarinet_quiet clarinet_in-minor clarinet_lively mandolin mandolin_quiet mandolin_in-minor mandolin_lively violin violin_quiet violin_in-minor violin_lively
- `country-lane` Country Lane / דרך כפרית; 104-116; major; shuffle; 0.52; clean_electric, steel_guitar, upright_bass, kit_brush; bright, warm, nostalgic
  - slow waltz bluesy violin violin_slow violin_waltz violin_bluesy old-piano old-piano_slow old-piano_waltz old-piano_bluesy banjo banjo_slow banjo_waltz banjo_bluesy
- `wooden-table` Wooden Table / שולחן עץ; 90-100; major; pop-straight; 0.46; steel_guitar, acoustic_bass, kit_cajon; warm, bright
  - evening in-minor latin piano piano_evening piano_in-minor piano_latin cello cello_evening cello_in-minor cello_latin flute flute_evening flute_in-minor flute_latin
- `high-meadow` High Meadow / אחו גבוה; 126-140; mixolydian; slow-6-8; 0.42; flute, steel_guitar, acoustic_bass, kit_frame_drums; bright, dreamy
  - quiet in-minor lively violin violin_quiet violin_in-minor violin_lively mandolin mandolin_quiet mandolin_in-minor mandolin_lively recorder recorder_quiet recorder_in-minor recorder_lively
- `front-room` Front Room / סלון ביתי; 70-80; major; none; 0.28; grand_piano, nylon_guitar, cello; warm, calm, romantic
  - in-minor waltz slow-build violin violin_in-minor violin_waltz violin_slow-build guitar guitar_in-minor guitar_waltz guitar_slow-build clarinet clarinet_in-minor clarinet_waltz clarinet_slow-build
- `dust-road-blues` Dust Road Blues / בלוז בדרך עפר; 82-94; blues; folk-stomp; 0.46; steel_guitar, upright_bass, kit_cajon; groovy, nostalgic
  - slow swung modal old-piano old-piano_slow old-piano_swung old-piano_modal clarinet clarinet_slow clarinet_swung clarinet_modal mandolin mandolin_slow mandolin_swung mandolin_modal
- `quiet-harbour` Quiet Harbour / מפרץ שקט; 66-76; dorian; none; 0.20; nylon_guitar, fretless_bass; calm, wistful
  - in-major in-six sunny oboe oboe_in-major oboe_in-six oboe_sunny cello cello_in-major cello_in-six cello_sunny whistle whistle_in-major whistle_in-six whistle_sunny
- `handmade` Handmade / עבודת יד; 86-96; major-pentatonic; soft-backbeat; 0.38; kalimba, ukulele, acoustic_bass, kit_soft_perc; warm, playful, bright
  - quiet afro in-minor recorder recorder_quiet recorder_afro recorder_in-minor marimba marimba_quiet marimba_afro marimba_in-minor clarinet clarinet_quiet clarinet_afro clarinet_in-minor

## World / מוזיקת עולם

- `irish-session` Irish Session / סשן אירי; 104-116; major; reel; 0.74; whistle, violin, steel_guitar, acoustic_bass, kit_frame_drums; energetic, festive, bright
  - modal in-six evening violin violin_modal violin_in-six violin_evening accordion accordion_modal accordion_in-six accordion_evening banjo banjo_modal banjo_in-six banjo_evening
- `celtic-harp` Celtic Harp / נבל קלטי; 60-70; dorian; rubato; 0.20; harp; calm, wistful, dreamy
  - in-major waltz slow-drum whistle whistle_in-major whistle_waltz whistle_slow-drum violin violin_in-major violin_waltz violin_slow-drum voice voice_in-major voice_waltz voice_slow-drum
- `kora-river` Harp River / נהר אפריקאי; 120-134; lydian; afro-6-8; 0.40; celtic_harp, acoustic_bass, kit_soft_perc; bright, calm
  - quiet in-mixolydian groove voice voice_quiet voice_in-mixolydian voice_groove flute flute_quiet flute_in-mixolydian flute_groove marimba marimba_quiet marimba_in-mixolydian marimba_groove
- `lagos-groove` Lagos Groove / גרוב מלאגוס; 104-116; dorian; afrobeat; 0.74; brass_section, clean_electric, finger_bass, kit_acoustic, kit_latin; groovy, energetic
  - evening in-six in-major tenor-sax tenor-sax_evening tenor-sax_in-six tenor-sax_in-major organ organ_evening organ_in-six organ_in-major e-guitar e-guitar_evening e-guitar_in-six e-guitar_in-major
- `savanna-morning` Savanna Morning / בוקר בסוואנה; 132-148; major-pentatonic; afro-6-8; 0.62; marimba, choir_ah, kalimba, finger_bass, kit_latin; bright, festive, warm
  - slow dance in-minor choir choir_slow choir_dance choir_in-minor pan-flute pan-flute_slow pan-flute_dance pan-flute_in-minor e-guitar e-guitar_slow e-guitar_dance e-guitar_in-minor
- `kyoto-rain` Kyoto Rain / גשם בקיוטו; 66-76; hirajoshi; taiko-slow; 0.30; koto, cello, kit_frame_drums; mysterious, calm
  - free-time modal electronic shakuhachi shakuhachi_free-time shakuhachi_modal shakuhachi_electronic erhu erhu_free-time erhu_modal erhu_electronic flute flute_free-time flute_modal flute_electronic
- `raga-evening` Raga Evening / ראגה לערב; 84-96; mixolydian; indian-keherwa; 0.42; saz, drone, fretless_bass, kit_soft_perc; soulful prayer, mysterious
  - free-time in-double-harmonic lively flute flute_free-time flute_in-double-harmonic flute_lively violin violin_free-time violin_in-double-harmonic violin_lively santur santur_free-time santur_in-double-harmonic santur_lively
- `kingston-sun` Kingston Sun / שמש בקינגסטון; 72-82; major; reggae-one-drop; 0.48; organ_jazz, clean_electric, finger_bass, kit_acoustic; warm, groovy, bright
  - in-minor on-ska slow trombone trombone_in-minor trombone_on-ska trombone_slow tenor-sax tenor-sax_in-minor tenor-sax_on-ska tenor-sax_slow e-guitar e-guitar_in-minor e-guitar_on-ska e-guitar_slow
- `rio-street` Rio Street / רחוב בריו; 96-108; major; samba; 0.76; flute, nylon_guitar, finger_bass, kit_latin; festive, energetic, groovy
  - evening in-minor lively trombone trombone_evening trombone_in-minor trombone_lively voice voice_evening voice_in-minor voice_lively accordion accordion_evening accordion_in-minor accordion_lively
- `cuban-night` Cuban Night / לילה קובני; 88-100; major; son-clave; 0.62; trumpet, steel_guitar, upright_bass, kit_latin; groovy, warm, festive
  - in-minor slow lively steel-guitar steel-guitar_in-minor steel-guitar_slow steel-guitar_lively flute flute_in-minor flute_slow flute_lively voice voice_in-minor voice_slow voice_lively
- `andes-wind` Andes Wind / רוח מהאנדים; 86-98; minor-pentatonic; folk-stomp; 0.50; ocarina, ukulele, acoustic_bass, kit_frame_drums; wistful, bright
  - slow in-major quiet mandolin mandolin_slow mandolin_in-major mandolin_quiet recorder recorder_slow recorder_in-major recorder_quiet harp harp_slow harp_in-major harp_quiet
- `tango-corner` Tango Corner / פינת טנגו; 118-130; harmonic-minor; tango; 0.58; accordion, violin, grand_piano, upright_bass; romantic, mysterious, elegant
  - slow waltz electronic violin violin_slow violin_waltz violin_electronic cello cello_slow cello_waltz cello_electronic guitar guitar_slow guitar_waltz guitar_electronic
- `silk-lantern` Silk Lantern / פנס משי; 64-76; major-pentatonic; none; 0.30; eastern_violin, koto, cello; elegant, wistful
  - in-minor lively slow-drum flute flute_in-minor flute_lively flute_slow-drum koto koto_in-minor koto_lively koto_slow-drum santur santur_in-minor santur_lively santur_slow-drum
- `trinidad-pans` Island Handpans / האנדפאן באיים; 88-98; major; samba; 0.66; handpan, finger_bass, kit_latin; festive, bright, playful
  - evening in-minor lively trumpet trumpet_evening trumpet_in-minor trumpet_lively flute flute_evening flute_in-minor flute_lively marimba marimba_evening marimba_in-minor marimba_lively
- `caucasus-gate` Caucasus Gate / שער הקווקז; 112-126; harmonic-minor; slow-6-8; 0.40; cello, drone, fretless_bass, kit_frame_drums; wistful, mysterious
  - free-time in-eastern-mode lively clarinet clarinet_free-time clarinet_in-eastern-mode clarinet_lively kemenche kemenche_free-time kemenche_in-eastern-mode kemenche_lively saz saz_free-time saz_in-eastern-mode saz_lively

## Seasonal and Holiday / עונות וחגים

- `snow-sleigh` Snow Sleigh / מזחלת בשלג; 108-120; major; sleigh; 0.62; glockenspiel, strings_pizz, string_ensemble, upright_bass, kit_brush; festive, bright, playful
  - swung waltz quiet flute flute_swung flute_waltz flute_quiet trumpet trumpet_swung trumpet_waltz trumpet_quiet clarinet clarinet_swung clarinet_waltz clarinet_quiet
- `christmas-eve` Christmas Eve / ערב חג המולד; 72-84; major; none; 0.24; choir_ah, grand_piano, cello; warm, calm, festive
  - waltz in-minor lush celesta celesta_waltz celesta_in-minor celesta_lush horn horn_waltz horn_in-minor horn_lush guitar guitar_waltz guitar_in-minor guitar_lush
- `fireside-jazz` Fireside Jazz / ג'אז ליד האח; 104-118; major; swing; 0.44; vibraphone, grand_piano, upright_bass, kit_brush; warm, festive, nostalgic
  - candlelit latin waltz tenor-sax tenor-sax_candlelit tenor-sax_latin tenor-sax_waltz muted-trumpet muted-trumpet_candlelit muted-trumpet_latin muted-trumpet_waltz piano piano_candlelit piano_latin piano_waltz
- `winter-window` Winter Window / חלון חורפי; 66-78; lydian; none; 0.20; celesta, harp, string_ensemble; dreamy, calm, wistful
  - in-minor waltz slow felt-piano felt-piano_in-minor felt-piano_waltz felt-piano_slow violin violin_in-minor violin_waltz violin_slow soft-choir soft-choir_in-minor soft-choir_waltz soft-choir_slow
- `spring-market` Spring Market / שוק אביבי; 104-116; major; soft-backbeat; 0.48; flute, strings_pizz, upright_bass, kit_soft_perc; bright, playful
  - quiet modal latin violin violin_quiet violin_modal violin_latin clarinet clarinet_quiet clarinet_modal clarinet_latin marimba marimba_quiet marimba_modal marimba_latin
- `summer-terrace` Summer Terrace / מרפסת קיץ; 78-88; major; samba; 0.52; nylon_guitar, ukulele, acoustic_bass, kit_latin; bright, warm, groovy
  - evening dance in-minor steel-pan steel-pan_evening steel-pan_dance steel-pan_in-minor alto-sax alto-sax_evening alto-sax_dance alto-sax_in-minor whistle whistle_evening whistle_dance whistle_in-minor
- `autumn-path` Autumn Path / שביל בסתיו; 68-80; melodic-minor; none; 0.26; cello, grand_piano, upright_bass; wistful, warm, nostalgic
  - in-major swung waltz clarinet clarinet_in-major clarinet_swung clarinet_waltz guitar guitar_in-major guitar_swung guitar_waltz flugelhorn flugelhorn_in-major flugelhorn_swung flugelhorn_waltz
- `ramadan-evening` Ramadan Evening / ערב רמדאן; 82-92; rast; wahda; 0.38; ney, oud, qanun, upright_bass, kit_frame_drums; soulful prayer, warm, festive
  - quiet in-huzam lively voice voice_quiet voice_in-huzam voice_lively qanun qanun_quiet qanun_in-huzam qanun_lively violin violin_quiet violin_in-huzam violin_lively
- `eid-morning` Eid Morning / בוקר עיד; 106-118; ajam; maqsum; 0.70; eastern_violin, qanun, oud, fretless_bass, kit_darbuka; festive, bright, energetic
  - evening in-rast on-khaliji qanun qanun_evening qanun_in-rast qanun_on-khaliji clarinet clarinet_evening clarinet_in-rast clarinet_on-khaliji buzuq buzuq_evening buzuq_in-rast buzuq_on-khaliji
- `hanukkah-lights` Hanukkah Lights / אורות חנוכה; 100-112; harmonic-minor; klezmer-sher; 0.60; klezmer_clarinet, accordion, upright_bass, kit_brush; festive, playful, warm
  - quiet in-major lively glockenspiel glockenspiel_quiet glockenspiel_in-major glockenspiel_lively violin violin_quiet violin_in-major violin_lively old-piano old-piano_quiet old-piano_in-major old-piano_lively
- `purim-parade` Purim Parade / עדלאידע; 120-134; ahava-raba; polka; 0.82; trumpet, klezmer_clarinet, accordion, tuba, kit_acoustic; festive, playful, energetic
  - in-major slow dance clarinet clarinet_in-major clarinet_slow clarinet_dance xylophone xylophone_in-major xylophone_slow xylophone_dance violin violin_in-major violin_slow violin_dance
- `sukkah-guests` Sukkah Guests / אורחים בסוכה; 100-112; major; hora; 0.54; mandolin, steel_guitar, upright_bass, kit_frame_drums; festive, warm
  - quiet in-minor lively clarinet clarinet_quiet clarinet_in-minor clarinet_lively flute flute_quiet flute_in-minor flute_lively choir choir_quiet choir_in-minor choir_lively
- `seder-night` Seder Night / ליל הסדר; 88-100; minor; nigun-walk; 0.42; clarinet, violin, grand_piano, upright_bass; warm, festive, nostalgic
  - quiet in-freygish lively violin violin_quiet violin_in-freygish violin_lively flute flute_quiet flute_in-freygish flute_lively oud oud_quiet oud_in-freygish oud_lively
- `honey-apple` Honey and Apple / תפוח בדבש; 76-88; adonai-malach; none; 0.28; clarinet, harp, cello; warm, soulful prayer, calm
  - in-minor waltz sunny violin violin_in-minor violin_waltz violin_sunny voice voice_in-minor voice_waltz voice_sunny flute flute_in-minor flute_waltz flute_sunny
- `harvest-day` Harvest Day / חג הביכורים; 108-120; dorian; hora; 0.58; flute, mandolin, acoustic_bass, kit_frame_drums; festive, bright, nostalgic
  - slow in-major on-dabke recorder recorder_slow recorder_in-major recorder_on-dabke accordion accordion_slow accordion_in-major accordion_on-dabke violin violin_slow violin_in-major violin_on-dabke
- `midnight-toast` Midnight Toast / כוסית בחצות; 114-122; major; disco; 0.76; brass_section, grand_piano, string_ensemble, finger_bass, kit_house; festive, energetic, elegant
  - evening swung in-minor vibraphone vibraphone_evening vibraphone_swung vibraphone_in-minor synth synth_evening synth_swung synth_in-minor tenor-sax tenor-sax_evening tenor-sax_swung tenor-sax_in-minor
- `rose-petals` Rose Petals / עלי ורדים; 90-104; major; slow-6-8; 0.30; violin, grand_piano, warm_pad, upright_bass; romantic, warm
  - latin waltz lush soprano-sax soprano-sax_latin soprano-sax_waltz soprano-sax_lush guitar guitar_latin guitar_waltz guitar_lush flugelhorn flugelhorn_latin flugelhorn_waltz flugelhorn_lush
