// K2: null cannot be a value of a non-null type 'String'.
class S<T, U : T & Any>(val x: U, val y: T & Any)
fun f() = S(null, "K")
