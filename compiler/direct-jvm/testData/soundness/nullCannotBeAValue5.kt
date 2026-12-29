// K2: null cannot be a value of a non-null type 'String'.
data class Some<T, U : T & Any>(val x: U, val y: T & Any)
fun f() = Some(null, "K")
