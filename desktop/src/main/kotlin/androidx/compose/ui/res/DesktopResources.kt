@file:Suppress("PackageDirectoryMismatch")
package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.storescore.app.platform.Words
import com.storescore.app.platform.drawing
import com.storescore.app.platform.uiLocale

// Android's functions for texts and pictures by number. The screens are shared with Android and call them; Compose for computers does not have them.

@Composable @ReadOnlyComposable
fun stringResource(id: Int): String = Words.text(uiLocale(), id)

@Composable @ReadOnlyComposable
fun stringResource(id: Int, vararg formatArgs: Any): String = Words.text(uiLocale(), id, *formatArgs)

@Composable @ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int, vararg formatArgs: Any): String = Words.plural(uiLocale(), id, count, *formatArgs)

@Composable @ReadOnlyComposable
fun stringArrayResource(id: Int): Array<String> = Words.array(uiLocale(), id)

@Composable
fun painterResource(id: Int): Painter = rememberVectorPainter(remember(id) { drawing(id) })
