// K2: receiver type 'A<*>' contains star projection which prohibits the use of 'fun add(o: T?): Int'.
abstract class A<T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int }
fun f(a: A<*>, s: CharSequence?) = a.add(s)
