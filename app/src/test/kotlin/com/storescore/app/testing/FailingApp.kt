package com.storescore.app.testing

import com.storescore.app.di.CatalogPresets
import com.storescore.app.di.StoreScoreApp
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.Composer
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.play.EngineParts
import com.storescore.engine.synth.SynthRendererFactory
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** It is noon when a test begins, whatever the hour of the machine: around midnight every shop is closed. */
open class NoonApp : StoreScoreApp() {
    private val ahead = Duration.between(Instant.now(), LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()))
    /** Turns the clock on. */
    @Volatile var days = 0L
    override val clock = { Instant.now() + ahead + Duration.ofDays(days) }
}

/** Cannot make music as long as it [fails], the way it is when memory is full. */
class FailingApp : NoonApp() {
    @Volatile var fails = true
    @Volatile var last: PieceRequest? = null
    val tries = AtomicInteger()
    /** A try takes as long as this is closed. */
    @Volatile var hold: CountDownLatch? = null

    override fun makeParts() = EngineParts(Styles, object : Composer {
        override fun compose(style: StyleSpec, request: PieceRequest) = if (!fails) ProceduralComposer.compose(style, request) else { last = request; tries.incrementAndGet(); hold?.await(20, TimeUnit.SECONDS); throw OutOfMemoryError("test") }
    }, SynthRendererFactory, CatalogPresets)
}
