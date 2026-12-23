@file:Suppress("unused")
package java.time.format
enum class TextStyle(internal val width: String) { FULL("long"), FULL_STANDALONE("long"), SHORT("short"), SHORT_STANDALONE("short"), NARROW("narrow"), NARROW_STANDALONE("narrow") }
