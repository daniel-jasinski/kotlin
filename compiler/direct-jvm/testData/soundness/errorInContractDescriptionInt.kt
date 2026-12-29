// K2: error in contract description: Int(1)is not a null.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun f(x: Any?) { contract { returns() implies (x == 1) } }
