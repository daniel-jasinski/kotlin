// FILE: a4.kt
package a4

interface K { fun removeAt(i: Int): Int }
open class C : java.util.LinkedList<Int>(), K

// FILE: f3.kt
package f3

interface B<T> { fun f() = true }
class C : B<Int> { fun test() { super<B<Int>>.f() } }

// FILE: f6.kt
package f6

interface B<T> { fun f() = true }
class C : B<Int> { fun test() { super<B>.f() } }

// FILE: h4.kt
package h4

abstract class M<K, V> : java.util.AbstractMap<K, V>() { override fun put(k: K, v: V): V? = null }

// FILE: h5.kt
package h5

abstract class M<V> : java.util.AbstractList<V>() { override fun iterator(): MutableIterator<V?> = null!! }

// FILE: h6.kt
package h6

abstract class M : java.util.AbstractList<Int>() { override fun iterator(): MutableIterator<Int> = null!! }

// FILE: h7.kt
package h7

abstract class M : java.util.AbstractList<Int>() { override fun iterator(): MutableIterator<Int?> = null!! }

// FILE: h8.kt
package h8

abstract class M : java.util.AbstractList<Int?>() { override fun iterator(): MutableIterator<Int> = null!! }

// FILE: h9.kt
package h9

abstract class M : java.util.AbstractList<Int?>() { override fun iterator(): MutableIterator<Int?> = null!! }

// FILE: k3.kt
package k3

abstract class M : java.util.AbstractList<Int>() { override fun listIterator(): MutableListIterator<Int?> = null!! }

// FILE: k4.kt
package k4

abstract class M : java.util.AbstractList<Int>() { override fun subList(a: Int, b: Int): MutableList<Int?> = null!! }

// FILE: k5.kt
package k5

abstract class M : java.util.AbstractList<Int>() { override fun set(a: Int, b: Int): Int? = null!! }

// FILE: k6.kt
package k6

abstract class M : java.util.AbstractList<Int>() { override fun removeAt(a: Int): Int? = null!! }

// FILE: k7.kt
package k7

abstract class M : java.util.AbstractList<Int>() { override fun get(a: Int): Int? = null!! }

// FILE: k9.kt
package k9

abstract class M : java.util.HashMap<String, Int>() { override fun get(a: String): Int? = null!! }

// FILE: l2.kt
package l2

abstract class M : java.util.HashMap<String, Int>() { override val keys: MutableSet<String> get() = null!! }

// FILE: box.kt
fun box(): String {
    return "OK"
}
