// K2: initialization of captured member values must be inlined.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class) inline fun once(crossinline f: () -> Unit) { contract { callsInPlace(f, InvocationKind.EXACTLY_ONCE) }; f() }
class C(b: List<Int>) { val a: String; init { once { a = "OK" } } }
fun box() = C(listOf()).a
