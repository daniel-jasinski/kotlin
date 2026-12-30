// K2: unresolved reference 'length' on receiver of type 'Nothing'.
class M<E>
fun <E> g(f: M<out E>): E = TODO()
fun f(a: M<out Nothing>) { g(a).length }
