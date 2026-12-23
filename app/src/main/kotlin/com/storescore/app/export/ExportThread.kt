package com.storescore.app.export

import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors

/** Where exports are made on a phone and on a computer. [yieldToMusic] puts the thread below the music that may be playing. */
class ExportThread(yieldToMusic: () -> Unit) {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread({ yieldToMusic(); r.run() }, "export").apply { isDaemon = true } }
    fun run(job: suspend () -> Unit) = worker.execute { runBlocking { job() } }
}
