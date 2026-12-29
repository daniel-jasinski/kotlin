// K2: error in contract description: String()is not a null.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun isStr(x: Any?): Boolean { contract { returns(true) implies (x == "") }; return x is String }
