// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> select(vararg x: T) = x[0]
fun <T> id1(x: T): T = x
fun <T> g(x: T, y: T): T = x
fun t() { select(id1(::g), id1 { }) }
