// K2: error in contract description: Empty contract block is not allowed.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun isStr(x: Any?): Boolean { contract { }; return x is String }
