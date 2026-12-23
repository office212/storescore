package com.storescore.app.system

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import java.io.File

/** Starts the program when the person signs in to the computer, without its window. Uses each system's own list, where it can also be switched off. */
class Autostart(private val kind: Computer.Kind = Computer.kind, private val home: File = File(System.getProperty("user.home")), private val program: String? = System.getProperty("jpackage.app-path")) {
    /** Only an installed program has a place to be started from. */
    val possible: Boolean get() = program != null

    private val file = if (kind == Computer.Kind.MAC) File(home, "Library/LaunchAgents/com.storescore.app.plist")
    else File(System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() && home.path == System.getProperty("user.home") } ?: "$home/.config", "autostart/storescore.desktop")

    var on: Boolean
        get() = Computer.quietly("autostart") { if (kind == Computer.Kind.WINDOWS) Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN, NAME) else file.isFile } ?: false
        set(value) {
            Computer.quietly("autostart") {
                if (kind == Computer.Kind.WINDOWS) {
                    if (value) Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN, NAME, "\"${program ?: return@quietly}\" $HIDDEN")
                    else if (on) Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN, NAME)
                } else if (value) { file.parentFile.mkdirs(); file.writeText(text(program ?: return@quietly)) } else file.delete()
            }
        }

    /** An update may have moved the program. */
    fun refresh() { if (possible && on) on = true }

    private fun text(program: String) = if (kind == Computer.Kind.MAC) """
        |<?xml version="1.0" encoding="UTF-8"?>
        |<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
        |<plist version="1.0"><dict>
        |  <key>Label</key><string>com.storescore.app</string>
        |  <key>ProgramArguments</key><array><string>${program.replace("&", "&amp;").replace("<", "&lt;")}</string><string>$HIDDEN</string></array>
        |  <key>RunAtLoad</key><true/>
        |</dict></plist>
        |""".trimMargin() else """
        |[Desktop Entry]
        |Type=Application
        |Name=StoreScore
        |Exec="${program.replace("\\", "\\\\\\\\").replace("\"", "\\\"").replace("$", "\\\\$").replace("`", "\\\\`").replace("%", "%%")}" $HIDDEN
        |Terminal=false
        |""".trimMargin()

    companion object {
        const val HIDDEN = "--hidden"
        private const val RUN = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        private const val NAME = "StoreScore"
    }
}
