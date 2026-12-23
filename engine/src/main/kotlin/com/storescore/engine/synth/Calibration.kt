package com.storescore.engine.synth

/** Measured by SynthTool in the test sources; do not edit by hand. */
internal object Calibration {
    private const val DATA = "grand_piano:-22.8 concert_grand:-23.4 bright_piano:-22.3 soft_piano:-23.5 felt_piano:-22.9 upright_piano:-22.0 " +
        "honky_tonk:-22.0 tack_piano:-21.1 parlour_piano:-21.7 lofi_piano:-22.8 muted_piano:-20.6 prepared_piano:-20.7 " +
        "electric_grand:-21.3 toy_piano:-20.9 rhodes:-23.9 rhodes_bright:-23.4 rhodes_mellow:-23.7 wurli:-21.6 " +
        "wurli_dirty:-23.9 fm_piano:-22.9 clavinet:-21.3 harpsichord:-21.7 harpsichord_octave:-21.3 harpsichord_lute:-20.0 " +
        "clavichord:-20.4 organ_jazz:-24.2 organ_ballad:-24.5 organ_gospel:-24.5 organ_percussive:-19.8 organ_church:-25.8 " +
        "organ_flute:-25.7 organ_reed:-25.8 harmonium:-25.6 accordion:-24.7 accordion_dry:-24.3 melodica:-24.3 " +
        "celesta:-22.0 violin:-25.1 violin_mute:-25.3 violin_ponticello:-26.9 violin_harmonics:-24.2 violin_romantic:-25.4 " +
        "fiddle:-25.9 viola:-26.4 cello:-25.6 cello_soft:-26.4 contrabass_arco:-26.0 viola_da_gamba:-26.3 " +
        "nyckelharpa:-28.9 string_ensemble:-26.0 strings_chamber:-27.3 strings_soft:-25.1 strings_tremolo:-25.6 strings_low:-24.8 " +
        "strings_high:-25.5 strings_vintage:-26.1 strings_marcato:-24.6 strings_pizz:-20.2 violin_pizz:-19.6 cello_pizz:-21.2 " +
        "strings_col_legno:-20.8 harp:-22.7 harp_near_board:-21.1 oud:-20.9 oud_soft:-21.3 oud_turkish:-20.1 " +
        "oud_bass:-22.6 qanun:-20.9 qanun_muted:-19.6 eastern_violin:-25.5 kemenche:-27.3 kemenche_black_sea:-26.7 " +
        "kamancheh:-27.8 rebab:-24.6 joza:-27.6 yayli_tanbur:-25.6 eastern_strings:-27.1 buzuq:-20.5 " +
        "saz:-20.4 saz_electric:-22.1 cura:-19.7 cumbus:-19.8 tar_lute:-20.0 setar:-20.1 " +
        "tanbur:-21.2 santur:-21.4 santur_soft:-22.0 rubab:-20.5 yemeni_oud:-19.7 oriental_synth_strings:-26.6 " +
        "flute:-24.1 alto_flute:-23.9 bass_flute:-24.4 piccolo:-24.6 flute_wood:-24.5 clarinet:-24.1 " +
        "bass_clarinet:-24.4 klezmer_clarinet:-24.6 turkish_clarinet:-24.3 oboe:-24.4 english_horn:-24.1 bassoon:-24.3 " +
        "ney:-24.3 ney_turkish:-24.2 kaval:-24.4 shepherd_flute:-24.3 soprano_sax:-24.3 alto_sax:-24.3 " +
        "tenor_sax:-24.4 baritone_sax:-24.3 sax_section:-25.4 recorder:-24.0 bass_recorder:-24.4 whistle:-24.2 " +
        "low_whistle:-24.3 ocarina:-23.9 whistling:-23.8 harmonica:-24.9 chromatic_harmonica:-23.9 woodwind_ensemble:-25.3 " +
        "trumpet:-24.4 trumpet_soft:-24.1 trumpet_muted:-24.8 trumpet_cup:-24.1 flugelhorn:-24.2 cornet:-24.2 " +
        "french_horn:-24.3 horn_section:-25.4 horn_stopped:-24.5 trombone:-24.2 trombone_plunger:-24.1 trombones:-25.3 " +
        "euphonium:-24.5 brass_section:-25.6 brass_soft:-26.8 brass_mizrahi:-25.1 shofar:-24.2 alphorn:-24.5 " +
        "synth_brass:-26.0 nylon_guitar:-22.2 nylon_bright:-20.2 nylon_soft:-21.7 steel_guitar:-22.4 steel_fingers:-22.8 " +
        "twelve_string:-21.7 steel_muted:-19.4 resonator_guitar:-21.0 parlor_guitar:-21.5 jazz_guitar:-21.9 clean_electric:-22.6 " +
        "tremolo_guitar:-20.1 ambient_guitar:-26.3 lead_guitar:-24.6 surf_guitar:-21.1 lofi_guitar:-22.4 funk_guitar:-19.8 " +
        "pedal_steel:-23.0 hawaiian_guitar:-22.5 mandolin:-19.9 mandola:-21.2 banjo:-19.9 banjo_open:-19.8 " +
        "ukulele:-20.3 ukulele_baritone:-20.9 bouzouki:-20.5 baglamas:-19.6 lute:-21.3 zither:-21.5 " +
        "celtic_harp:-22.0 upright_bass:-22.2 upright_bass_slap:-21.7 jazz_bass_soft:-23.6 acoustic_bass:-23.3 finger_bass:-23.4 " +
        "vintage_bass:-21.8 pick_bass:-23.5 slap_bass:-23.0 muted_bass:-19.8 fretless_bass:-23.7 guitarron:-21.5 " +
        "gimbri:-21.3 piano_bass:-23.9 synth_bass:-23.5 square_bass:-24.2 house_bass:-19.1 sub_bass:-24.6 " +
        "deep_808:-21.8 dub_bass:-23.2 reese_bass:-24.7 wah_bass:-23.9 moog_bass:-24.4 tuba:-24.6 " +
        "kit_acoustic:-20.4 kit_jazz:-20.0 kit_brush:-19.9 kit_rods:-20.1 kit_vintage:-20.2 kit_studio_big:-19.6 " +
        "kit_soft_perc:-19.4 kit_cajon:-20.0 kit_latin:-20.2 kit_bossa:-19.5 kit_afro:-19.8 kit_lofi:-19.8 " +
        "kit_electronic:-19.7 kit_house:-19.8 kit_808:-20.3 kit_synthwave:-20.3 kit_minimal:-22.2 kit_orchestral:-21.7 " +
        "kit_march:-20.5 kit_folk:-20.4 kit_kids:-19.5 kit_sleigh:-20.1 timpani:-22.4 rototoms:-20.0 " +
        "kit_darbuka:-18.9 kit_darbuka_metal:-18.6 kit_doholla:-19.4 kit_riq:-19.1 kit_riq_soft:-19.4 kit_frame_drums:-19.5 " +
        "kit_bendir:-18.8 kit_daf:-18.7 kit_tar_frame:-19.4 kit_mazhar:-18.9 kit_davul:-19.0 kit_dohol:-20.3 " +
        "kit_tombak:-19.4 kit_kudum:-19.1 kit_sagat:-19.7 kit_khaliji:-20.0 kit_yemenite:-20.3 kit_takht:-18.9 " +
        "kit_mizrahi_stage:-19.1 warm_pad:-21.4 glass_pad:-27.0 air_pad:-23.3 analog_pad:-24.6 dark_pad:-23.0 " +
        "bright_pad:-26.2 choir_pad:-24.2 strings_pad:-25.8 organ_pad:-27.3 fifth_pad:-23.9 ocean_pad:-21.4 " +
        "shimmer_pad:-22.8 tape_pad:-25.5 sweep_pad:-24.5 drone:-21.1 drone_strings:-21.9 synth_pluck:-19.6 " +
        "soft_pluck:-18.6 marimba_pluck:-15.1 poly_keys:-23.8 house_stab:-18.6 synth_lead:-25.0 soft_lead:-25.0 " +
        "whistle_lead:-24.1 square_lead:-24.4 synthwave_lead:-26.1 theremin:-23.9 synth_voice:-24.9 sync_keys:-23.6 " +
        "pulse_seq:-13.4 granular_cloud:-23.9 choir_ah:-25.3 choir_oo:-25.4 choir_mm:-24.4 choir_oh:-26.8 " +
        "mens_choir:-26.4 mens_choir_oy:-25.1 womens_choir:-25.2 boys_choir:-25.7 choir_whisper:-26.0 chamber_voices:-25.0 " +
        "doo_choir:-22.5 voice_lead:-24.0 voice_tenor:-24.1 voice_cantor:-24.2 voice_hum:-24.2 voice_eastern:-24.7 " +
        "voice_ee:-25.6 throat_singing:-23.1 vibraphone:-22.3 vibraphone_dry:-23.3 vibraphone_bowed:-25.1 marimba:-20.7 " +
        "marimba_bass:-21.6 balafon:-20.1 xylophone:-20.4 wood_xylophone:-22.4 glockenspiel:-21.8 glockenspiel_soft:-21.7 " +
        "music_box:-21.7 music_box_old:-20.4 kalimba:-21.6 mbira:-21.3 tubular_bells:-23.1 church_bell:-23.1 " +
        "hand_bells:-22.7 fm_bells:-22.8 crystal_bells:-22.8 singing_bowl:-24.3 crystal_bowl:-26.0 gong:-24.9 " +
        "gamelan:-22.1 wind_chimes:-21.7 glass_harp:-23.4 temple_blocks:-21.8 cowbells_tuned:-20.3 koto:-20.2 " +
        "shamisen:-21.7 guzheng:-21.7 pipa:-19.9 sitar:-22.9 tanpura:-24.7 sarod:-21.4 " +
        "kora:-21.6 ngoni:-19.6 charango:-19.9 cuatro:-20.4 balalaika:-20.4 cimbalom:-22.7 " +
        "shakuhachi:-24.8 pan_flute:-24.4 quena:-24.4 bansuri:-24.1 dizi:-24.9 duduk:-24.0 " +
        "zurna:-24.8 bagpipes:-24.6 mijwiz:-25.0 erhu:-25.8 sarangi:-26.4 didgeridoo:-23.4 " +
        "steel_pan:-21.2 handpan:-23.6 handpan_low:-23.2 tongue_drum:-24.2 kit_taiko:-22.1 kit_tabla:-20.7 " +
        "kit_djembe:-19.9"
    private const val RECORDED = "grand_piano:-1.9 concert_grand:-2.6 bright_piano:-2.6 soft_piano:-2.4 felt_piano:-3.0 upright_piano:-2.3 " +
        "honky_tonk:-1.5 tack_piano:-0.9 parlour_piano:-2.6 lofi_piano:-3.5 muted_piano:0.1 fm_piano:-2.7 " +
        "harpsichord:-3.1 harpsichord_octave:-2.5 harpsichord_lute:-2.5 organ_church:-3.8 organ_flute:-2.6 organ_reed:-4.5 " +
        "harmonium:-4.2 accordion:-5.1 accordion_dry:-5.2 melodica:-3.1 celesta:-1.1 violin:-2.6 " +
        "violin_mute:4.0 violin_ponticello:-7.6 violin_romantic:-3.9 fiddle:-4.4 viola:-1.6 cello:-6.1 " +
        "cello_soft:-0.2 contrabass_arco:-2.4 viola_da_gamba:-2.2 nyckelharpa:-4.0 string_ensemble:-3.6 strings_chamber:-3.8 " +
        "strings_soft:2.4 strings_tremolo:-7.1 strings_low:-5.4 strings_high:-2.6 strings_vintage:-3.6 strings_marcato:-1.7 " +
        "strings_pizz:-1.0 violin_pizz:-0.7 cello_pizz:-3.3 harp:-1.7 harp_near_board:2.9 oud:-0.4 " +
        "oud_soft:-0.7 oud_turkish:-2.0 oud_bass:-2.7 qanun:-0.5 qanun_muted:-0.6 eastern_violin:-4.9 " +
        "kemenche:-3.9 kemenche_black_sea:-5.9 kamancheh:-5.1 rebab:-4.9 joza:-6.7 yayli_tanbur:-8.1 " +
        "eastern_strings:-1.7 buzuq:-2.4 saz:-2.9 saz_electric:-2.3 cura:-1.4 tar_lute:-1.6 " +
        "setar:-2.4 tanbur:-0.2 santur:-1.7 santur_soft:-1.2 yemeni_oud:-1.2 flute:-4.4 " +
        "alto_flute:-5.1 bass_flute:-3.5 piccolo:-4.0 flute_wood:-6.7 clarinet:-4.0 bass_clarinet:-3.9 " +
        "klezmer_clarinet:-2.7 turkish_clarinet:-4.0 oboe:-4.9 english_horn:-3.3 bassoon:-3.7 ney:-4.6 " +
        "ney_turkish:-4.2 kaval:-6.6 soprano_sax:-6.2 alto_sax:-5.0 tenor_sax:-5.2 baritone_sax:-5.8 " +
        "sax_section:-3.9 recorder:-4.9 bass_recorder:-2.6 whistle:-5.7 low_whistle:-4.6 ocarina:-3.8 " +
        "harmonica:-2.6 chromatic_harmonica:-3.4 woodwind_ensemble:-4.7 trumpet:-6.0 trumpet_soft:-4.4 trumpet_muted:-2.6 " +
        "trumpet_cup:-3.5 flugelhorn:-4.4 cornet:-3.3 french_horn:-5.7 horn_section:-3.7 horn_stopped:-5.7 " +
        "trombone:1.7 trombones:-3.0 euphonium:-4.3 brass_section:-3.3 brass_soft:-2.3 brass_mizrahi:-5.4 " +
        "alphorn:-6.9 nylon_guitar:-1.2 nylon_bright:-2.4 nylon_soft:-1.6 steel_guitar:-1.4 steel_fingers:-2.3 " +
        "twelve_string:-2.8 steel_muted:2.2 resonator_guitar:-4.2 parlor_guitar:-2.6 jazz_guitar:-2.5 clean_electric:-3.5 " +
        "tremolo_guitar:0.2 ambient_guitar:-1.1 surf_guitar:-6.6 lofi_guitar:-1.3 funk_guitar:-0.0 pedal_steel:-3.6 " +
        "hawaiian_guitar:-2.4 mandolin:-0.6 mandola:-2.4 banjo:-0.4 banjo_open:-1.3 ukulele:-1.4 " +
        "ukulele_baritone:-1.9 bouzouki:-1.5 baglamas:-1.3 lute:-2.8 zither:-1.8 celtic_harp:-2.1 " +
        "upright_bass:-3.2 jazz_bass_soft:-4.2 acoustic_bass:-4.8 finger_bass:-3.4 vintage_bass:-1.0 pick_bass:-3.5 " +
        "muted_bass:-1.1 fretless_bass:-4.3 guitarron:-0.1 tuba:-4.0 kit_acoustic:-0.3 kit_jazz:0.2 " +
        "kit_brush:1.3 kit_rods:-0.3 kit_vintage:4.1 kit_studio_big:-0.6 kit_soft_perc:2.1 kit_cajon:1.2 " +
        "kit_latin:1.4 kit_bossa:-4.0 kit_afro:0.2 kit_lofi:3.7 kit_orchestral:0.9 kit_march:2.9 " +
        "kit_folk:1.7 kit_kids:-1.1 kit_sleigh:-0.1 timpani:-0.7 kit_darbuka:0.2 kit_darbuka_metal:0.5 " +
        "kit_doholla:-1.0 kit_riq:1.6 kit_riq_soft:5.9 kit_frame_drums:0.5 kit_bendir:0.9 kit_daf:1.1 " +
        "kit_tar_frame:-0.4 kit_mazhar:-0.2 kit_davul:1.0 kit_dohol:2.8 kit_tombak:3.5 kit_sagat:2.9 " +
        "kit_khaliji:2.0 kit_takht:0.4 kit_mizrahi_stage:0.9 drone:1.5 choir_ah:-4.1 choir_oo:-5.1 " +
        "choir_oh:-3.8 mens_choir:-4.7 mens_choir_oy:-4.5 womens_choir:-3.7 doo_choir:-3.4 voice_lead:-4.9 " +
        "voice_tenor:-1.1 voice_cantor:-2.1 vibraphone:-2.9 vibraphone_dry:-4.1 vibraphone_bowed:-0.8 marimba:-1.9 " +
        "marimba_bass:-3.3 balafon:0.5 xylophone:-0.7 wood_xylophone:-2.4 glockenspiel:0.0 glockenspiel_soft:0.4 " +
        "kalimba:-0.4 mbira:-1.7 tubular_bells:-2.7 church_bell:-2.3 hand_bells:-3.1 gong:-4.1 " +
        "wind_chimes:-2.6 glass_harp:-6.6 temple_blocks:0.5 cowbells_tuned:0.2 koto:-1.2 guzheng:-0.8 " +
        "cuatro:-1.4 cimbalom:-3.2 bagpipes:-5.3 didgeridoo:-7.9 handpan:-2.4 handpan_low:-4.6 " +
        "tongue_drum:-1.8 kit_tabla:-0.4 kit_djembe:0.1"
    private fun read(s: String): Map<String, Float> = s.split(' ').filter { it.isNotEmpty() }.associate { it.substringBefore(':') to it.substringAfter(':').toFloat() }
    private val map = read(DATA)
    private val takes = read(RECORDED)
    /** dB for the recorded or the synthetic version of an instrument. */
    fun of(id: String, recorded: Boolean): Float? = if (recorded) takes[id] else map[id]
}
