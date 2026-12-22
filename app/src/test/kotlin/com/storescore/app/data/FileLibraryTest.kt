package com.storescore.app.data

import com.storescore.app.testing.day
import com.storescore.app.testing.week
import com.storescore.engine.model.MixerState
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.app.Application
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class FileLibraryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val file get() = File(tmp.root, "library.json")

    private fun filled(): FileLibrary = FileLibrary(file).apply {
        update { it.copy(favoriteStyles = listOf("a", "b"), week = week(), programs = listOf(day("x"), day("y")), playlists = listOf(Playlist("p", "Evening", listOf(PlayItem.Preset("1", "soft-jazz", 3))))) }
        flush()
    }

    @Test fun `everything survives a restart`() { val a = filled().data.value; assertEquals(a, FileLibrary(file).data.value) }

    @Test fun `a file cut off in the middle falls back to the version before it`() {
        val lib = filled(); val before = lib.data.value
        lib.update { it.copy(favoriteStyles = listOf("c")) }; lib.flush()
        file.writeText(file.readText().take(200))
        assertEquals(before, FileLibrary(file).data.value)
        assertTrue(File(file.path + ".damaged").exists())
    }

    @Test fun `death between the two renames loses nothing`() {
        val a = filled().data.value
        file.renameTo(File(file.path + ".new"))
        assertEquals(a, FileLibrary(file).data.value)
    }

    @Test fun `one unreadable program does not cost the others`() {
        val a = filled().data.value
        val text = file.readText(); val at = text.indexOf("\"id\":\"y\"")
        file.writeText(text.substring(0, at) + text.substring(at).replaceFirst("\"closesAt\":\"19:00", "\"closesAt\":\"lunch"))
        File(file.path + ".bak").delete()
        val b = FileLibrary(file).data.value
        assertEquals(listOf("x"), b.programs.map { it.id }); assertEquals(a.playlists, b.playlists); assertEquals(a.week, b.week); assertEquals(a.favoriteStyles, b.favoriteStyles)
    }

    @Test fun `nothing is written twice`() {
        filled(); assertTrue(file.delete())
        Thread.sleep(500) // The delayed write of the update comes after 150 ms.
        assertTrue(!file.exists())
    }

    @Test fun `rubbish becomes an empty library`() { file.writeText("\u0000\u0000"); assertEquals(0, FileLibrary(file).data.value.programs.size) }

    @Test fun `many quick changes from several threads all arrive`() {
        val lib = FileLibrary(file)
        List(4) { t -> Thread { repeat(50) { i -> lib.update { it.copy(favoriteInstruments = it.favoriteInstruments + "$t-$i") } } }.apply { start() } }.forEach { it.join() }
        lib.flush()
        assertEquals(200, FileLibrary(file).data.value.favoriteInstruments.toSet().size)
    }

    @Test fun `the session comes back with its title`() {
        val f = File(tmp.root, "session.json"); val s = com.storescore.app.testing.stored(com.storescore.app.testing.ENDLESS, java.time.Instant.ofEpochSecond(1_800_000_000), mixer = MixerState())
        SessionStore(f).write(s, true)
        assertEquals(s, SessionStore(f).read())
        // .github/emulator-test.sh reads the file with these patterns.
        val text = f.readText()
        assertEquals("7", Regex("\"track\":\\{\"request\":\\{[^}]*\"seed\":(-?[0-9]+)").find(text)!!.groupValues[1])
        assertEquals("${40 * 44100}", Regex("\"positionFrames\":([0-9]+)").find(text)!!.groupValues[1])
    }
}
