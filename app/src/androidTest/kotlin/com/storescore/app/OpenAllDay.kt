package com.storescore.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.engine.catalog.Presets
import com.storescore.engine.session.Block
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.WeekProgram
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalTime

/** Not a test: gives the script a shop that is open around the clock, for the restart of the phone. */
@RunWith(AndroidJUnit4::class)
class OpenAllDay {
    @Test fun prepare() {
        Device.fresh()
        val day = DayProgram("d", "Open", listOf(Block("b", LocalTime.MIDNIGHT, BlockContent.OfItem(PlayItem.Preset("p", Presets.beginner[0].id, 3)))), LocalTime.MIDNIGHT, closesNextDay = true)
        Device.app.library.update { it.copy(settings = it.settings.copy(businessType = "CAFE"), week = WeekProgram("w", "", DayOfWeek.entries.associateWith { day })) }
        Device.app.library.flush()
    }
}
