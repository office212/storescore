package com.storescore.app.core

/** Hand-made dependency container. The real one is built in StoreScoreApp; tests and screenshots pass fakes. */
class AppGraph(val library: Library, val player: Player, val exporter: Exporter, val health: Health, val studio: Studio, val tunes: Tunes)
