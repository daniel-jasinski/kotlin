// FILE: a1.kt
package a1

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return when (value) { is String -> 1 as T; else -> value } }; return clone(v0) }

// FILE: a2.kt
package a2

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return value.hashCode() as T }; return clone(v0) }

// FILE: a3.kt
package a3

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return Pair(value, clone(value)) as T }; return clone(v0) }

// FILE: a4.kt
package a4

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return clone(value) as T }; return clone(v0) }

// FILE: a5.kt
package a5

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return value as? T ?: value }; return clone(v0) }

// FILE: a6.kt
package a6

fun f(v0: Any?): Any? { fun <T> clone(value: T): T { return listOf(1).map { value } as T }; return clone(v0) }

// FILE: a7.kt
package a7

abstract class B; interface Mp { fun <T : B> ms(t: T): T; fun <T : E0> me(t: T): T }
open class E0
fun f(m: Mp, v0: Any?): Any? { fun <T> clone(value: T): T { return when (value) { is B -> m.ms(value); is E0 -> m.me(value); else -> value } }; return clone(v0) }

// FILE: box.kt
fun box(): String {
    return "OK"
}
