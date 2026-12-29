// FILE: a1.kt
package a1

abstract class CV<out T>(open val value: T)
class KV(value: Value) : CV<KV.Value>(value) { sealed class Value { data class N(val v: Int) : Value(); data class L(val type: String) : Value() }
 fun g(): String { when (value) { is Value.L -> return value.type; is Value.N -> { return "" } } } }

// FILE: a2.kt
package a2

abstract class CV<out T>(val value: T)
class KV(value: Value) : CV<KV.Value>(value) { open class Value;  class L(val type: String) : Value()
 fun g(): String { return if (value is L) value.type else "" } }

// FILE: a3.kt
package a3

abstract class CV<out T>(open val value: T)
class KV(value: Any) : CV<Any>(value) { 
 fun g(): Int { return if (value is String) value.length else 1 } }

// FILE: a4.kt
package a4

open class CV(open val value: Any)
class KV(value: Any) : CV(value) { 
 fun g(): Int { return if (value is String) value.length else 1 } }

// FILE: a6.kt
package a6

open class CV { open val value: Any = 1 }
class KV : CV() 
 fun g(k: KV): Int { return if (k.value is String) k.value.length else 1 }

// FILE: a9.kt
package a9

interface CV { val value: Any }
class KV(override val value: Any) : CV
 fun g(k: CV): Int { return if (k is KV && k.value is String) k.value.length else 1 }

// FILE: box.kt
fun box(): String {
    return "OK"
}
