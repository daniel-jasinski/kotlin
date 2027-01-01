package sample

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.remember
import kotlin.coroutines.EmptyCoroutineContext

@Composable
fun Show(theme: Theme, size: Int = remember { theme.style.size }) = println("${theme.style.name} of $size")

private object Nothing : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit
    override fun insertBottomUp(index: Int, instance: Unit) = Unit
    override fun remove(index: Int, count: Int) = Unit
    override fun move(from: Int, to: Int, count: Int) = Unit
    override fun onClear() = Unit
}

private fun stability(type: Class<*>) = type.getField("\$stable").getInt(null)

fun main() {
    println("stable: ${stability(Style::class.java)}, changing: ${stability(Theme::class.java)}")
    Composition(Nothing, Recomposer(EmptyCoroutineContext)).setContent { Show(Theme(Style("bold", 7))) }
}
