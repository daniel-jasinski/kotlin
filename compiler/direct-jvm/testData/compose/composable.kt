// CASE: alias
import support.*
import androidx.compose.runtime.Composable as C
@C fun Mine() { }
fun box() = "x"
// CASE: alias2
import support.*
@Comp fun Mine() { }
fun box() = "x"
// CASE: argT
import support.*
import androidx.compose.runtime.*
fun box(): String { listOf<@Composable () -> Unit>(); return "x" }
// CASE: asT
import support.*
import androidx.compose.runtime.*
fun box(): String { val a: Any = 1; a as? @Composable () -> Unit; return "x" }
// CASE: below
import support.*
fun box(): String { Below().v; return "x" }
// CASE: bound
import support.*
fun box(): String { bound({ }); return "x" }
// CASE: call
import support.*
import androidx.compose.runtime.*
@Composable fun Mine() { Show(1) }
fun box() = "x"
// CASE: content
import support.*
fun box(): String { val c = content; return "x" }
// CASE: delegate
import support.*
class D(d: Drawn2) : Drawn2 by d
fun box(): String { return "${D(object : Drawn2 {}).fine()}" }
// CASE: delegateA
import support.*
class D(d: Drawn) : Drawn by d
fun box(): String { return "x" }
// CASE: funtype
import support.*
import androidx.compose.runtime.*
fun f(g: @Composable () -> Unit) { }
fun box(): String { return "x" }
// CASE: funtype2
import support.*
import androidx.compose.runtime.*
fun f(g: List<Map<Int, @Composable () -> Unit>>) { }
fun box(): String { return "x" }
// CASE: getter
import support.*
import androidx.compose.runtime.*
val z: Int @Composable get() = 1
val y: Int get() = 1
fun box(): String { return "x" }
// CASE: getterSite
import support.*
import androidx.compose.runtime.*
@get:Composable val z: Int get() = 1
fun box(): String { return "x" }
// CASE: give
import support.*
fun box(): String { give(); return "x" }
// CASE: giveRef
import support.*
fun box(): String { val g = ::give; return "x" }
// CASE: inherit
import support.*
class D : Drawn2
fun box(): String { return "${D().fine()}" }
// CASE: inheritI
import support.*
interface D : Drawn2
fun box(): String { return "x" }
// CASE: lambda
import support.*
import androidx.compose.runtime.*
fun box(): String { val g = @Composable { }; return "x" }
// CASE: lay
import support.*
fun box(): String { lay { }; return "x" }
// CASE: lay2
import support.*
fun box(): String { lay2(); return "x" }
// CASE: localType
import support.*
import androidx.compose.runtime.*
fun box(): String { val g: (@Composable () -> Unit)? = null; return "x" }
// CASE: other
import support.*
fun box(): String { return "${Plain(1).other(listOf())}" }
// CASE: part
import support.*
fun box(): String { val p = Plain(1).part; return "x" }
// CASE: qualified
import support.*
@androidx.compose.runtime.Composable fun Mine() { }
fun box() = "x"
// CASE: sam
import support.*
val x = Sam { }
fun box(): String { return "x" }
// CASE: slot
import support.*
fun box(): String { Slot({ }); return "x" }
// CASE: slotType
import support.*
class X(val s: Slot?)
fun box(): String { X(null).s?.f; return "x" }
// CASE: slots
import support.*
fun box(): String { return "${slots.size}" }
// CASE: starOwn
import support.*
import androidx.compose.runtime.*
typealias Q = @Composable () -> Unit
fun box(): String { return "x" }
// CASE: superT
import support.*
import androidx.compose.runtime.*
class U : @Composable () -> Unit { @Composable override fun invoke() { } }
fun box(): String { return "x" }
// CASE: theme
import support.*
import androidx.compose.runtime.*
fun box(): String { val x = @Composable { Theme.size }; return "x" }
// CASE: typealias
import support.*
val x: Content = { }
fun box(): String { return "x" }
// CASE: upper
import support.*
import androidx.compose.runtime.*
class U<T : @Composable () -> Unit>
fun box(): String { return "x" }
// CASE: with
import support.*
fun box(): String { 1.with2 { }; return "x" }
// CASE: inheritAbstract
import support.*
abstract class D : AbstractDrawn()
fun box(): String { return "x" }
// CASE: inheritBoth
import support.*
class D : OpenDrawn(), Drawn3
fun box(): String { D(); return "x" }
// CASE: callInherited
import support.*
class D : OpenDrawn()
val f = D::Draw
fun box(): String { return "x" }
