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
import java.util.concurrent.atomic.AtomicInteger

/** Cannot make music as long as it [fails], the way it is when memory is full. */
class FailingApp : StoreScoreApp() {
    @Volatile var fails = true
    @Volatile var last: PieceRequest? = null
    val tries = AtomicInteger()

    override fun makeParts() = EngineParts(Styles, object : Composer {
        override fun compose(style: StyleSpec, request: PieceRequest) = if (!fails) ProceduralComposer.compose(style, request) else { last = request; tries.incrementAndGet(); throw OutOfMemoryError("test") }
    }, SynthRendererFactory, CatalogPresets)
}

/** Its clock can be turned on by days. */
class TurnedApp : StoreScoreApp() {
    @Volatile var days = 0L
    override val clock = { java.time.Instant.now().plus(java.time.Duration.ofDays(days)) }
}
