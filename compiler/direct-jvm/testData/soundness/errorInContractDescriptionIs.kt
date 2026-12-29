// K2: error in contract description: 'v' is not a value parameter.
@file:OptIn(ExperimentalContracts::class)
import kotlin.contracts.*
class R(val v: Any?)
fun R.fine(): Boolean { contract { returns(true) implies (this@fine.v is String) }; return v is String }
