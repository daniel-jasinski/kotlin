// K2: unresolved reference 'length' on receiver of type 'Nothing'.
class M<E : CharSequence>
fun <E : CharSequence> g(f: M<out E>): E = TODO()
fun f(a: M<out Nothing>) { g(a).length }
