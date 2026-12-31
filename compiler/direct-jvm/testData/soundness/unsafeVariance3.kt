// K2: receiver type 'A<CapturedType(*)>' contains star projection which prohibits the use of 'fun add(o: T?): Int'.
abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int }
class B<T : CharSequence>(private val z: A<T>) { fun a() = z }
fun f(b: B<*>, s: CharSequence?): Int = b.a().add(s)
