// K2: initialization of captured member values must be inlined.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class) fun once(f: () -> Unit) { contract { callsInPlace(f, InvocationKind.EXACTLY_ONCE) }; f() }
class C(b: List<Int>) { val a: String; init { once { a = "" } } }
