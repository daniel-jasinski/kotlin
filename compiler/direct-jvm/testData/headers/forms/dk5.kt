package forms.dk5
fun interface P<T> { fun g(a: T): Any? }
class L<E> { fun <V> map(f: java.util.function.Function<in E, V>): L<V> = L(); fun map(vararg f: java.util.function.Function<in E, *>): L<Any> = L() }
class F(val message: String, val n: Int)
fun f(l: L<F>) = l.map(F::message)
fun g(l: L<F>) = l.map(F::message, F::n)
