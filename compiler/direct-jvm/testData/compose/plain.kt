// CASE: comment
import support.*
/** Composable */ fun box(): String { return "Composable" }
// CASE: overl
import support.*
import androidx.compose.runtime.*
@Stable class A(var x: Int); @Immutable data class B(val x: A)
fun box(): String { return B(A(1)).x.x.toString() }
// CASE: runtime
import support.*
import androidx.compose.runtime.*
class St { val s = mutableStateOf(1); var t by mutableIntStateOf(2); val d = derivedStateOf { s.value + t } }
fun box(): String { val s = St(); s.s.value = 5; return "${s.d.value}" }
// CASE: take
import support.*
fun box(): String { take { }; return "${Plain(1).fine()} ${Theme.fine}" }
// CASE: inherit
import support.*
open class D : OpenDrawn() { val y = fine() }
class E : D(), Plainer
interface Plainer { fun fine(): Int }
class G(val x: Int) : GenericDrawn<Int>()
fun box(): String { return "${D().y} ${E().fine()} ${G(3).x}" }
