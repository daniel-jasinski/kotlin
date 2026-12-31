// K2: argument type mismatch: actual type is '(Int) -> ??? (Unknown lambda return type)', but 'MF<Int>' was expecte
fun interface MF<T> { fun a(h: T): T }
fun <T> id(x: T): T = x
val m: MF<Int> = id({ x: Int -> x })
