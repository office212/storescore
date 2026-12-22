package com.storescore.app.data

import android.content.Context

val Context.isHebrew: Boolean get() = resources.configuration.locales[0].language.let { it == "iw" || it == "he" }
