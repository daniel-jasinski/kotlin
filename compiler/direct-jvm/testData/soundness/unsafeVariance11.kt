// K2: receiver type 'A<CapturedType(*)>' contains star projection which prohibits the use of 'fun contains(o: T?): Boolean'.
abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int; abstract operator fun plus(o: @UnsafeVariance T?): Int; abstract operator fun get(o: @UnsafeVariance T?): Int; abstract operator fun set(o: Int, v: @UnsafeVariance T?); abstract operator fun contains(o: @UnsafeVariance T?): Boolean; abstract operator fun invoke(o: @UnsafeVariance T?): Int; abstract infix fun inf(o: @UnsafeVariance T?): Int; var w: @UnsafeVariance T? = null; abstract operator fun plusAssign(o: @UnsafeVariance T?); abstract operator fun compareTo(o: @UnsafeVariance T?): Int; abstract fun two(o: A<@UnsafeVariance T>?): Int; abstract fun fn(f: (T) -> Int): Int; abstract fun gn(f: () -> @UnsafeVariance T?): Int }
class B<T : CharSequence>(val a: A<T>) { fun m(): A<T> = a }
fun <T : CharSequence> B<T>.x(): A<T> = a
fun <T : CharSequence> y(b: B<T>): A<T> = b.a
val <T : CharSequence> B<T>.z: A<T> get() = a
class D<T : CharSequence>(val b: B<T>)
class L<T : CharSequence>(val b: List<A<T>>)
fun f(b: B<*>, s: CharSequence?, d: D<*>, l: L<*>, b2: B<out CharSequence>) { val r = s in b.a }
