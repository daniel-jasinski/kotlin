// K2: unresolved reference 'b' on receiver of type 'Nothing'.
abstract class P<K>
abstract class T<K : Nothing> : P<K>() { fun b(): K = TODO() }
interface B { fun b() }
fun f(): P<out B> = TODO()
fun t() { val w = f() as? T ?: return; w.b().b() }
