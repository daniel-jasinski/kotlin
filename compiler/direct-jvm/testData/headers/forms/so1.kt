package forms.so1
interface In<in E>
class A : In<A>
class B : In<B>
fun <T> select(x: T, y: T) = x ?: y
fun foobar(a: A, b: B) = select(a, b)
