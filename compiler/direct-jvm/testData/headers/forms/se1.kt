package forms.se1
fun interface SF<T, R> : java.io.Serializable { fun f(t: T): R }
fun a() = SF<Int, Int> { it }
fun b(s: SF<String, Int>) = 1
fun c() = b { it.length }
fun d() = b(String::length)
fun e(x: Int) = SF<Int, Int> { it + x }
