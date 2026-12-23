@file:Suppress("unused", "UNUSED_PARAMETER")
package java.nio.file
import java.io.File
enum class StandardCopyOption { REPLACE_EXISTING, ATOMIC_MOVE }
object Files { fun move(from: File, to: File, vararg how: StandardCopyOption) = File.move(from, to) }
