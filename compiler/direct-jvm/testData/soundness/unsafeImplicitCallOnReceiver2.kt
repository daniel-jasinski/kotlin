// K2: unsafe implicit 'invoke' call on receiver of nullable type 'A1?'. Consider using a safe call '?.invoke' or non-null asserted call '!!()'.
interface K2; interface A1 { operator fun K2.invoke(): String = "" }
fun with1(a: A1?.() -> Unit) { a(object : A1 {}) }
fun f(k: K2) { with1 { k() } }
