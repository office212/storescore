@file:JsModule("./page.mjs")
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.app.system

// What the screens ask of the browser. Written in resources/page.mjs.

external fun start(memory: JsAny)
external fun size(name: String): Int
external fun read(name: String, into: Int)
external fun language(): String
/** The language of the page that led here, if it said so. Only the first time. */
external fun wished(): String
/** What stands behind the question mark of the address: see com.storescore.engine.share.Link. */
external fun query(): String
/** The address names no particular music any more. */
external fun plain()
external fun copy(text: String)
/** Hands the music of this link to the app, on a phone with Android. Who does not have the app gets to the landing page. */
external fun openApp(query: String)
external fun android(): Boolean
external fun clock24(): Boolean
external fun still(): Boolean
/** Null when nothing was kept under this name. */
external fun kept(name: String): String?
external fun keep(name: String, text: String): Boolean
external fun leaving(then: () -> Unit)

/** Starts the worker that makes the music, and the speaker it plays to. */
external fun music(library: String, session: String?, safe: Boolean, hear: (String) -> Unit)
external fun ask(text: String)
external fun quiet(on: Boolean)
/** The second worker: files, and whatever takes long. It is started when it is first needed. */
external fun help(text: String, hear: (String) -> Unit)
external fun helpAway()
/** The browser keeps the speaker shut until somebody touches the page. */
external fun shut(then: (Boolean) -> Unit)
external fun seen(then: (Boolean) -> Unit)

external fun screenOn(on: Boolean)
external fun whole(on: Boolean)
external fun title(text: String)
external fun setLanguage(language: String, rtl: Boolean)
external fun keys(then: (String) -> Boolean)
/** Whether the touch that ends now was taken away by the system, for the way back from the edge of a phone for example. */
external fun touchTaken(): Boolean
/** What the system shows about the music, on the lock screen for example, and what somebody presses there: play, pause, nexttrack. */
external fun media(name: String?, text: String, on: Boolean)
external fun mediaKeys(then: (String) -> Unit)
/** Where the piece is and how long it is, in seconds, for the bar that the system draws. 0 of 0 without a piece. */
external fun mediaPlace(at: Double, of: Double, on: Boolean)
/** Somebody has moved that bar: to which second. */
external fun mediaSeek(then: (Double) -> Unit)
/** Tells when the server has a newer version of the page. */
external fun newer(then: () -> Unit)
external fun reload()

/** Offers tools to the assistant of a browser that has one: a list in JSON, and who is asked: which question, which tool, what in JSON. */
external fun assistants(tools: String, call: (Int, String, String) -> Unit)
external fun toolSaid(id: Int, text: String)

external fun room(then: (Double) -> Unit)
external fun pdf(name: String, from: Int, n: Int): String
/** Hands files over: names, places and kinds, one after the other. */
external fun give(list: String)
external fun forgetFiles()
external fun deflate(from: Int, n: Int, then: (Int) -> Unit)
external fun deflated(into: Int)
external fun ready()

/** Lays what [lines] says over the page for screen readers, and passes on what is pressed there: which element, what, and a number for sliders. */
external fun reader(lines: () -> String, act: (Int, String, Double) -> Unit)
external fun readerSoon()
