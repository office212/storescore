package com.storescore.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.system.OneProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.awt.Rectangle
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SystemTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun `starting with the computer is one file that comes and goes`() {
        val linux = Autostart(Computer.Kind.LINUX, tmp.root, "/opt/store score/bin/StoreScore")
        assertFalse(linux.on); linux.on = true; assertTrue(linux.on)
        val f = File(tmp.root, ".config/autostart/storescore.desktop")
        assertTrue(f.readText(), "Exec=\"/opt/store score/bin/StoreScore\" --hidden" in f.readText().lines())
        linux.on = false; assertFalse(f.exists())

        val mac = Autostart(Computer.Kind.MAC, tmp.root, "/Applications/Store & Score.app/Contents/MacOS/StoreScore")
        mac.on = true
        val plist = File(tmp.root, "Library/LaunchAgents/com.storescore.app.plist").readText()
        assertTrue(plist, "<string>/Applications/Store &amp; Score.app/Contents/MacOS/StoreScore</string><string>--hidden</string>" in plist)
        assertTrue(plist.startsWith("<?xml"))
    }

    @Test fun `a program that is not installed cannot be started with the computer`() {
        val a = Autostart(Computer.Kind.LINUX, tmp.root, null)
        assertFalse(a.possible); a.on = true; assertFalse(a.on)
    }

    @Test fun `the second program knocks at the first`() {
        val first = OneProgram(tmp.root); val second = OneProgram(tmp.root)
        assertTrue(first.claim())
        val shown = CountDownLatch(1); first.listen { shown.countDown() }
        assertFalse(second.claim())
        assertTrue(shown.await(3, TimeUnit.SECONDS))
        first.release(); assertTrue(second.claim()); second.release()
    }

    @Test fun `the window opens where it was, unless that place is gone`() {
        val one = Rectangle(0, 0, 1920, 1080); val two = Rectangle(1920, 0, 1920, 1080)
        val f = WindowPlace(File(tmp.root, "window"))
        f.keep(WindowState(position = WindowPosition(2000.dp, 100.dp), size = DpSize(900.dp, 700.dp)))
        val n = File(tmp.root, "window").readText().trim().split(' ').map { it.toInt() }
        assertEquals(WindowPosition(2000.dp, 100.dp), WindowPlace.state(n, listOf(one, two)).position); assertEquals(DpSize(900.dp, 700.dp), WindowPlace.state(n, listOf(one, two)).size)
        assertFalse(WindowPlace.state(n, listOf(one)).position is WindowPosition.Absolute)
        // Some desktops give less than was asked for. That must not add up from day to day.
        val g = WindowPlace(File(tmp.root, "window")); val s = g.state(listOf(one, two)); s.size = DpSize(s.size.width - 8.dp, s.size.height - 5.dp); g.keep(s)
        assertEquals(DpSize(900.dp, 700.dp), WindowPlace(File(tmp.root, "window")).state(listOf(one, two)).size)
        s.size = DpSize(700.dp, 600.dp); g.keep(s); assertEquals("708 605", File(tmp.root, "window").readText().split(' ').subList(2, 4).joinToString(" "))
        s.placement = WindowPlacement.Maximized; s.size = DpSize(1920.dp, 1080.dp); g.keep(s); assertEquals("708 605 1", File(tmp.root, "window").readText().split(' ').drop(2).joinToString(" "))
        // The first time, also on a small laptop, it fits.
        assertEquals(DpSize(1152.dp, 648.dp), WindowPlace.state(null, listOf(Rectangle(0, 0, 1280, 720))).size)
    }

    @Test fun `the folder of the music has the name of the program`() = assertEquals("StoreScore", Computer.musicDir.name)
}
