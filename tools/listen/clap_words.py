"""Descriptions put to the audio-text model. Each question is a set of good and bad answers; the score is good minus bad similarity, times 100.
Candidates that failed validation (docs/LISTENING.md) are removed, not kept for show."""
ASK = {
    "real_vs_synth": (["a live recording of musicians playing real acoustic instruments", "a studio recording of real instruments"],
                      ["cheap synthesizer music", "a MIDI file played by a computer sound card", "a ringtone with fake instruments"]),
    "tuned": (["music played perfectly in tune"], ["music played out of tune", "badly detuned instruments"]),
    "melody": (["a beautiful memorable melody", "a well composed piece of music"], ["random notes with no melody", "someone pressing random piano keys"]),
    "pleasant": (["pleasant beautiful music"], ["unpleasant annoying music", "harsh dissonant noise"]),
    "human": (["an expressive performance by a master musician"], ["a mechanical robotic performance without feeling"]),
    "pro": (["a professional high quality recording"], ["an amateur low quality recording"]),
}
GENRE = {
    "CAFE": "relaxed cafe jazz and bossa nova", "RETAIL": "modern pop and house music for a fashion store", "SPA": "calm ambient spa music", "HOTEL": "elegant hotel lobby lounge music",
    "OFFICE": "calm instrumental music for concentration", "KIDS": "cheerful children's music", "MIDDLE_EASTERN": "traditional Arabic music with oud and qanun, maqam", "HASIDIC": "klezmer and hasidic Jewish music",
    "MEDITERRANEAN": "Greek and Mediterranean folk music", "JAZZ": "a jazz combo playing", "CLASSICAL": "classical chamber music", "LOFI": "lo-fi hip hop beats", "ELECTRONIC": "electronic house and downtempo music",
    "ACOUSTIC": "acoustic guitar folk music", "WORLD": "traditional world folk music", "SEASONAL": "festive holiday music",
}
