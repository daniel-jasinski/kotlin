package sample

import androidx.compose.runtime.Composable

/** Only K2 compiles this. */
@Composable
fun Show(theme: Theme, style: Style) = Unit

private fun stability(type: Class<*>) = type.getField("\$stable").getInt(null)

fun main() = println("stable: ${stability(Style::class.java)}, changing: ${stability(Theme::class.java)}")
