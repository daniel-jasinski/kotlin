// K2: cannot infer type for type parameter 'R'. Specify it explicitly. inapplicable candidate(s): fun add(o: CapturedType(*)?): Int
abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int; abstract operator fun plus(o: @UnsafeVariance T?): Int; abstract operator fun get(o: @UnsafeVariance T?): Int; abstract operator fun set(o: Int, v: @UnsafeVariance T?); abstract operator fun contains(o: @UnsafeVariance T?): Boolean; abstract operator fun invoke(o: @UnsafeVariance T?): Int; abstract infix fun inf(o: @UnsafeVariance T?): Int; var w: @UnsafeVariance T? = null; abstract operator fun plusAssign(o: @UnsafeVariance T?); abstract operator fun compareTo(o: @UnsafeVariance T?): Int; abstract fun two(o: A<@UnsafeVariance T>?): Int; abstract fun fn(f: (T) -> Int): Int; abstract fun gn(f: () -> @UnsafeVariance T?): Int }
class B<T : CharSequence>(val a: A<T>) { fun m(): A<T> = a }
fun <T : CharSequence> B<T>.x(): A<T> = a
fun <T : CharSequence> y(b: B<T>): A<T> = b.a
val <T : CharSequence> B<T>.z: A<T> get() = a
class D<T : CharSequence>(val b: B<T>)
class L<T : CharSequence>(val b: List<A<T>>)
class C2<out T : CharSequence>(val a: A<T>)
fun <T : CharSequence> i(x: A<T>): A<T> = x
fun <T> j(x: T): T = x
fun f(b: B<*>, s: CharSequence?, a: A<*>, c: C2<*>, m: List<A<*>>, n: MutableList<A<*>>, q: MutableList<out A<*>>) { listOf("a").map(b.a::add) }
