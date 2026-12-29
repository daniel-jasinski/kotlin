// K2: argument type mismatch: actual type is 'PR<CapturedType(*)#1>', but 'PR<CapturedType(*)#2>' was expected.
interface PS<S : PS<S>>; class I : PS<I>
abstract class PR<E : PS<E>>
fun <E : PS<E>> g(a: PR<E>, b: PR<E>) = "OK"
fun f(x: PR<*>) = g(x, x)
