package forms.dk6
class F(val message: String, var n: Int, val o: Int?) { val String.e: Int get() = 1 }
val F.ext get() = message.length
fun interface K<T, R> { fun m(t: T): R }
fun interface I<T> { fun m(t: T): Int }
fun <T, R> k(k: K<T, R>, t: T) = k.m(t)
fun i(k: I<F>) = k
fun a(f: F) = k(F::message, f)
fun b(f: F) = i(F::ext)
fun c(f: F) = i(F::n)
fun d(f: F) = K(F::n)
fun e(f: F) = K<F, Any?>(F::o)
fun f(f: F) = java.util.function.Supplier(f::n)
fun g(f: F) = java.util.function.Supplier<Any?>(f::ext)
fun h(f: F) = java.util.function.ToIntFunction(F::n)
fun k(l: List<F>) = l.stream().map(F::message).toList()
fun m(l: List<F>) = java.util.Comparator.comparing(F::message).thenComparing(F::n)
fun n(l: List<F>) = l.stream().mapToInt(F::n).sum()
val top = 1
fun p() = java.util.function.IntSupplier(::top)
fun q() = Runnable(::p)
