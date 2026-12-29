// FILE: a1.kt
package a1

abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int }
fun f(a: A<*>, s: CharSequence?) = a.add(s)

// FILE: a3.kt
package a3

abstract class A<out T : CharSequence> { abstract fun add(o: List<@UnsafeVariance T>): Int }
fun f(a: A<*>, s: List<CharSequence>) = a.add(s)

// FILE: a4.kt
package a4

abstract class A<out T : CharSequence> { abstract fun add(o: MutableList<@UnsafeVariance T>): Int }
fun f(a: A<*>, s: MutableList<CharSequence>) = a.add(s)

// FILE: a5.kt
package a5

abstract class A<out T : CharSequence> { abstract fun add(o: Comparable<@UnsafeVariance T>): Int }
fun f(a: A<*>, s: Comparable<CharSequence>) = a.add(s)

// FILE: a7.kt
package a7

abstract class A<out T : CharSequence> { abstract var p: @UnsafeVariance T? }
fun f(a: A<*>, s: CharSequence?) { a.p = s }

// FILE: a8.kt
package a8

abstract class A<out T : CharSequence> { abstract fun add(o: @UnsafeVariance T?): Int }
class B<out T : CharSequence>(val a: A<T>)
fun f(b: B<*>, s: CharSequence?) = b.a.add(s)

// FILE: a9.kt
package a9

fun f(a: List<*>, s: Any?) = a.contains(s)
fun g(a: Collection<*>, s: Any?) = a.contains(s)

// FILE: b1.kt
package b1

open class Z; class Y : Z()
abstract class A<out T : Z> { abstract fun add(o: @UnsafeVariance T?): T }
fun f(a: A<*>, s: A<*>): Z = a.add(Z())
fun g(a: A<Y>, s: A<*>): Z = a.add(Y())

// FILE: box.kt
fun box(): String {
    return "OK"
}
