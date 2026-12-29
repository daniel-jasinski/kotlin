// K2: overload resolution ambiguity between candidates:
@JvmName("g1") fun g(f: () -> Int) = 1
@JvmName("g2") fun g(f: () -> String) = ""
fun h() { val a: Int = g { 1 } }
