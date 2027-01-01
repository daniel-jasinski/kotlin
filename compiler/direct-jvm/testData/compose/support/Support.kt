package support
import androidx.compose.runtime.*
@Composable fun Show(x: Int) { }
fun take(f: () -> Unit) { f() }
fun lay(f: @Composable () -> Unit) { }
fun lay2(x: Int = 1, f: (@Composable () -> Unit)? = null) { }
val current: Int @Composable get() = 1
val content: @Composable () -> Unit = { }
var slots: List<@Composable (Int) -> Unit> = listOf()
class Slot(val f: @Composable () -> Unit)
class Plain(val x: Int) { @Composable fun Draw() { }; fun fine() = 1; val part: @Composable () -> Unit = { } ; fun other(f: List<@Composable () -> Unit>) = 1 }
interface Drawn { @Composable fun Draw(); fun fine() = 2 }
interface Drawn2 { @Composable fun Draw() { }; fun fine() = 2 }
open class OpenDrawn { @Composable open fun Draw() { }; fun fine() = 5; open val size: Int @Composable get() = 1 }
abstract class AbstractDrawn { @Composable abstract fun Draw() }
open class GenericDrawn<T> { @Composable open fun Draw(x: T) { } }
interface Drawn3 { @Composable fun Draw() }
typealias Content = @Composable () -> Unit
typealias Comp = Composable
fun interface Sam { @Composable fun Go() }
open class Base2<T>(val v: T)
class Below : Base2<@Composable () -> Unit>({ })
fun <T : @Composable () -> Unit> bound(x: T) { }
inline fun <T> T.with2(f: @Composable T.() -> Unit) { }
object Theme { val size: Int @Composable get() = 3; val fine = 4 }
fun give(): @Composable () -> Unit = { }
