// K2: unresolved reference 'length' on receiver of type 'Any?'.
import kotlin.contracts.*
@OptIn(ExperimentalContracts::class)
fun isStr(x: Any?): Boolean { contract { returns(true) implies (x is String) }; return x is String }
fun f(x: Any?) = if (isStr(x)) 1 else x.length
