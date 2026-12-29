// K2: 'val' cannot be reassigned.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class) inline fun once(f: () -> Unit) { contract { callsInPlace(f, InvocationKind.AT_LEAST_ONCE) }; f() }
class C(b: List<Int>) { val a: String; init { once { a = "OK" } } }
