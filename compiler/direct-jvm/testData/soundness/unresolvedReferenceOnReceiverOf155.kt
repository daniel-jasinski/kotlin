// K2: unresolved reference 'length' on receiver of type 'Nothing'.
class M<out E : CharSequence>
fun <E : CharSequence> g(f: M<E>): E = TODO()
fun f(a: M<Nothing>) { g(a).length }
