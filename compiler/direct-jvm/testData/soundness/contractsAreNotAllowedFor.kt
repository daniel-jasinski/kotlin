// K2: contracts are not allowed for open or override functions.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
open class A { open fun isStr(x: Any?): Boolean { contract { returns(true) implies (x is String) }; return x is String } }
