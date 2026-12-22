package com.storescore.app.core

import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.WeekProgram
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable enum class ThemeChoice { SYSTEM, LIGHT, DARK }
@Serializable enum class LanguageChoice { SYSTEM, ENGLISH, HEBREW }

@Serializable
data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val language: LanguageChoice = LanguageChoice.SYSTEM,
    /** BusinessType name, null until onboarding is done. */
    val businessType: String? = null,
    val businessName: String = "",
    /** Start the week program by itself at opening time. */
    val autoStartProgram: Boolean = true,
    /** Without a program: carry on with the last music when the phone is switched on. */
    val startOnBoot: Boolean = false,
    /** Lower the music instead of pausing it when another app speaks. */
    val duck: Boolean = true,
    val crossfadeSec: Int = 6,
    val counterModeBrightness: Float = 0.35f,
    val counterModeAuto: Boolean = false,
    val reliabilityAsked: Boolean = false,
)

@Serializable
data class SavedPiece(val id: String, val title: String, val request: PieceRequest, val savedAtEpochMs: Long, val longForm: Boolean = false)

@Serializable
data class LibraryData(
    val version: Int = 1,
    val settings: Settings = Settings(),
    val favoriteStyles: List<String> = emptyList(),
    val favoritePresets: List<String> = emptyList(),
    /** Newest first, at most 30. */
    val recentStyles: List<String> = emptyList(),
    val favoriteInstruments: List<String> = emptyList(),
    val pieces: List<SavedPiece> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val programs: List<DayProgram> = emptyList(),
    val week: WeekProgram? = null,
)

/** All user data, one JSON file on the device, written atomically. */
interface Library {
    val data: StateFlow<LibraryData>
    /** [change] must be pure; it may run more than once. */
    fun update(change: (LibraryData) -> LibraryData)
}
