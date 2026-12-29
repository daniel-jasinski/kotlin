// K2: unsafe implicit 'invoke' call on receiver of nullable type 'A1?'. Consider using a safe call '?.invoke' or non-null asserted call '!!()'.
interface K1; interface K2; interface A1 { operator fun K2.invoke(): String = "" }
interface A2 { operator fun K1.invoke(): Int = 1 }
val A1.k: K1 get() = object : K1 {}
val A2.k: K2 get() = object : K2 {}
fun with1(a: A1?.() -> Unit) { a(object : A1 {}) }
fun with2(a: A2.() -> Unit) { a(object : A2 {}) }
fun main() { with1 { with2 { k() } } }
