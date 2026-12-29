// FILE: jo1.kt
package jo1

fun f(a: MutableList<String>?, b: Boolean) { val x = a ?: mutableListOf(); x.add("a"); val y = if (b) listOf(1) else emptyList(); val z: List<Int> = y
  val m = if (b) mapOf("a" to listOf(1)) else mapOf("b" to emptyList()); val m2: Map<String, List<Int>> = m
  val w = when { b -> hashMapOf(1 to "a"); else -> emptyMap() }; val w1: Map<Int, String> = w
  val s = if (b) arrayListOf("a") else java.util.Collections.emptyList(); val s1: List<String> = s }
fun box(): String { f(null, true); return "OK" }

// FILE: jo3.kt
package jo3

class Bx<T>; fun <T> bx() = Bx<T>()
fun f(a: Bx<String>?) { val x = a ?: bx(); val y: Bx<String> = x }
fun g(a: Bx<out CharSequence>?) { val x = a ?: bx(); val y: Bx<out CharSequence> = x }
fun box() = "OK"

// FILE: jo5.kt
package jo5

fun f(a: ArrayList<String>?) { val x = a ?: Pair(1, null).second ?: emptyList(); x.size; val y = a?.toSet() ?: emptyList() ; y.iterator().next() }
fun box() = "OK"

// FILE: box.kt
fun box(): String {
    jo1.box().let { if (it != "OK") return "jo1: $it" }
    jo3.box().let { if (it != "OK") return "jo3: $it" }
    jo5.box().let { if (it != "OK") return "jo5: $it" }
    return "OK"
}
