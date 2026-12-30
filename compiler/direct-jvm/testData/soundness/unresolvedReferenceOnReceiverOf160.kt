// K2: unresolved reference 'length' on receiver of type 'Nothing'.
interface M<F>
fun <E> g(f: M<out E>): E = TODO()
fun <E> h(f: M<E>): E = TODO()
fun <T, S : T> M<in S>.m1(): M<T?> = TODO()
fun <T : Comparable<T>, S : T> M<in S>.m2(): M<T?> = TODO()
fun <T, S : T> M<in S>.m3(): M<T> = TODO()
fun <T> M<in T>.m4(): M<T> = TODO()
fun <T, S : T> M<S>.m5(): M<T> = TODO()
fun <T, S : T> S.m6(): M<T> = TODO()
fun <T, S : T> S.m7(): T = TODO()
fun <K : Any> nn(k: K?): K = TODO()
fun f(x: M<String>) {
nn(g(x.m2())).length
}
