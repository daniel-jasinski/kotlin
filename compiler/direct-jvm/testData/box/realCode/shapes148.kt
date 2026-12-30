// FILE: c2.kt
package c2

abstract class A : Collection<String> { fun <E> toArray(a: Array<E>): Array<E> = TODO() }

// FILE: c3.kt
package c3

abstract class A : Collection<String> { fun <E> toArray(a: Array<out E>): Array<E> = TODO() }

// FILE: c4.kt
package c4

abstract class A : Collection<String> { fun <E> toArray(a: Array<E>): Array<out E> = TODO() }

// FILE: c6.kt
package c6

abstract class A : Collection<String> { fun toArray(): Array<String> = TODO() }

// FILE: c7.kt
package c7

abstract class A : Collection<String> { fun toArray(): Array<Any?> = TODO() }

// FILE: c8.kt
package c8

abstract class A : Collection<String> { fun <E : Any> toArray(a: Array<E>): Array<E> = TODO() }

// FILE: d2.kt
package d2

abstract class A : Collection<String> { fun toArray(): Array<out Any?> = TODO() }

// FILE: d3.kt
package d3

abstract class A : Collection<String> { fun toArray(): Array<in String> = TODO() }

// FILE: e6.kt
package e6

class O(internal val x: Int) { fun f() = object { fun r(): Int { class L { inline fun g() = x }; return L().g() } } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
