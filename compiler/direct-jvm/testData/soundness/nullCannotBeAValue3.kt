// K2: null cannot be a value of a non-null type 'Z'.
open class Z; class Y : Z()
abstract class A<out T : Z> { abstract fun add(o: @UnsafeVariance T?, p: @UnsafeVariance T): T }
fun f(a: A<*>, s: A<*>): Z = a.add(null, null)
