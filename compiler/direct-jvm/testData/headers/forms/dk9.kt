package forms.dk9
class L<E> { fun map(vararg f: java.util.function.Function<in E, *>): Int = 1; fun map(f: java.util.function.Function<in E, *>): String = "" ; fun map(f: (E) -> Any?): Long = 1 }
class F(val message: String, val n: Int)
fun f(l: L<F>) = l.map(F::message)
fun g(l: L<F>) = l.map { it.message }
fun h(l: L<F>, p: java.util.function.Function<F, String>) = l.map(p)
