// K2: conflicting declarations:
class Koin(val a: Int)
val Koin = { x: String -> x }
fun f() = Koin(1).a
fun g() = Koin("").length
