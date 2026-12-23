package com.storescore.app.data

import android.content.Context
import java.io.File

/**
 * Everything lives in device-protected storage: a phone that restarts at night can then play in the morning before anybody has unlocked it.
 * That storage is encrypted too, only not with the owner's PIN, and it holds no secrets.
 */
object Storage {
    fun dir(context: Context): File = context.createDeviceProtectedStorageContext().filesDir
}

val Context.isHebrew: Boolean get() = resources.configuration.locales[0].language.let { it == "iw" || it == "he" }
