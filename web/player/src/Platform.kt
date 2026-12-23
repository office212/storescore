@file:Suppress("PackageDirectoryMismatch")
package com.storescore.app.platform

import com.storescore.web.js.warn

fun logError(message: String, e: Throwable) = warn("$message: ${e.stackTraceToString().take(1500)}")
