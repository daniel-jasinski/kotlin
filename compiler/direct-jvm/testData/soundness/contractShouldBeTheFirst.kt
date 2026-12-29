// K2: contract should be the first statement.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun isStr(x: Any?): Boolean { println(); contract { returns(true) implies (x is String) }; return x is String }
