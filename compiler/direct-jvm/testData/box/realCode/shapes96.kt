// FILE: a1.kt
package a1

class C : java.util.HashMap<Any, Int>() { override fun getOrDefault(key: Any, d: Int) = 123 }
fun box(): String { val m: Map<out Any?, Int> = C(); val j = m as java.util.Map<Any?, Any?>; return if (j.getOrDefault(null, 5) == 5 && j.getOrDefault("", 5) == 123) "OK" else "F" }

// FILE: a2.kt
package a2

class C : java.util.HashMap<Any, Long>() { override fun getOrDefault(key: Any, d: Long) = 123L }
fun box(): String { val j = C() as java.util.Map<Any?, Any?>; return if (j.getOrDefault(null, 5L) == 5L && j.getOrDefault("", 5L) == 123L) "OK" else "F" }

// FILE: a3.kt
package a3

class C : java.util.HashMap<Any, String>() { override fun getOrDefault(key: Any, d: String) = "a" }
fun box(): String { val j = C() as java.util.Map<Any?, Any?>; return if (j.getOrDefault(null, "b") == "b" && j.getOrDefault("", "b") == "a") "OK" else "F" }

// FILE: a4.kt
package a4

class C : java.util.HashMap<Any, Int>() { override fun get(key: Any): Int? = 123 }
fun box(): String { val j = C() as java.util.Map<Any?, Any?>; return if (j.get(null) == null && j.get("") == 123) "OK" else "F" }

// FILE: a5.kt
package a5

class C : java.util.HashMap<Any, Int>() { override fun remove(key: Any): Int? = 123 }
fun box(): String { val j = C() as java.util.Map<Any?, Any?>; return if (j.remove(null) == null && j.remove("") == 123) "OK" else "F" }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    return "OK"
}
