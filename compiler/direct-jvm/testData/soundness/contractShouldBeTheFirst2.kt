// K2: contract should be the first statement.
import kotlin.contracts.*
fun f(x: Any?) { println(); contract { returns() implies (x != null) } }
