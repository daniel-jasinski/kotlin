// K2: overload resolution ambiguity between candidates:
suspend fun s() = 1
fun s(i: Int) = 1
fun f() { val x = ::s }
