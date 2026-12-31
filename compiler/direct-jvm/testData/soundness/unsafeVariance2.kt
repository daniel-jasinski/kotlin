// K2: receiver type 'A<CapturedType(out String)>' contains out projection which prohibits the use of 'fun add(o: T): Int'.
abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T): Int }
class B<T : CharSequence>(val a: A<T>)
fun f(b: B<out String>, s: String) = b.a.add(s)
