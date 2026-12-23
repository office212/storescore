@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.web.js

// Everything these stand-ins ask of the browser.
fun now(): Double = js("Date.now()")
fun random(): Int = js("crypto.getRandomValues(new Int32Array(1))[0]")
fun uuid(): String = js("crypto.randomUUID ? crypto.randomUUID() : ([1e7]+-1e3+-4e3+-8e3+-1e11).replace(/[018]/g, c => (c ^ crypto.getRandomValues(new Uint8Array(1))[0] & 15 >> c / 4).toString(16))")
fun normalize(text: String, form: String): String = js("text.normalize(form)")
fun zoneName(): String = js("(Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC')")
/** Minutes east of Greenwich where the computer is, at a moment. */
fun offsetHere(ms: Double): Int = js("-new Date(ms).getTimezoneOffset()")
/** The same for any zone, or -100000 when the browser does not know it. */
fun offsetOf(zone: String, ms: Double): Int = js("""{
  const kept = globalThis.__storescoreZones || (globalThis.__storescoreZones = {});
  let f = kept[zone];
  if (f === undefined) { try { f = new Intl.DateTimeFormat('en-US', { timeZone: zone, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric' }); } catch (e) { f = null; } kept[zone] = f; }
  if (!f) return -100000;
  const p = {}; for (const x of f.formatToParts(ms)) p[x.type] = +x.value;
  return Math.round((Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute, p.second) - Math.floor(ms / 1000) * 1000) / 60000);
}""")
/** Names of days and months as the browser writes them in [language]. */
fun dateText(language: String, options: String, ms: Double): String = js("new Intl.DateTimeFormat(language, Object.assign({ timeZone: 'UTC' }, JSON.parse(options))).format(ms)")
/** 1 Monday to 7 Sunday. */
fun firstDay(language: String): Int = js("""{ try { const l = new Intl.Locale(language); const w = l.getWeekInfo ? l.getWeekInfo() : l.weekInfo; if (w) return w.firstDay; } catch (e) {} return language.includes('IL') || language.includes('US') || language === 'he' ? 7 : 1; }""")
fun warn(text: String): Unit = js("console.warn(text)")
fun steady(): Double = js("performance.now()")
/** The memory in which bytes change hands between Kotlin and the browser. */
fun memory(): JsAny = js("wasmExports.memory")
