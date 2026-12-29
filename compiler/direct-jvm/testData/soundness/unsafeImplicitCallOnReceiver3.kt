// K2: unsafe implicit 'invoke' call on receiver of nullable type 'A.I?'. Consider using a safe call '?.invoke' or non-null asserted call '!!()'.
class A { interface I { operator fun B.invoke() = 1 } ; class B }
fun t(a: A.I?, b: A.B) { with(a) { b() } }
