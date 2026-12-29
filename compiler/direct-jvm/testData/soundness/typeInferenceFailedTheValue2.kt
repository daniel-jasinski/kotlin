// K2: type inference failed. The value of the type parameter 'T' must be mentioned in input types (argument types, receiver type, or expected t...
open class A; class B : A()
interface I
fun f(l: List<A>, i: I) = i in l
fun g(l: Set<B>, i: A) = l.contains(i)
fun h(l: Set<String>, i: CharSequence) = l.contains(i)
fun k(l: Collection<A?>, i: B?) = i in l
fun m(m: Map<out A, String>, i: B) = m[i] == null && m.containsKey(i) && m.contains(i)
fun <T : A> n(m: Map<T, String>, i: T) = m[i]
fun box() = if (g(setOf(), A())) "no" else "OK"
