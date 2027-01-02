interface A<T> { fun String.g(x: T): T }
interface D<T> : A<T> { override fun String.g(x: T): T }
class I<T> : A<T> { override fun String.g(x: T) = x }
class E<T>(a: A<T>) : D<T>, A<T> by a
private fun result(): String { val d: D<Int> = E(I()); return with(d) { "".g(5) }.toString() + E::class.java.declaredMethods.map { it.toGenericString() }.sorted() }

fun box(): String = result().let { if (it == "5[public T E.g(java.lang.String,T)]") "OK" else it }
