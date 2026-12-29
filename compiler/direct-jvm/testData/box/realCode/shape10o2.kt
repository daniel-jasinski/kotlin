// FILE: a.kt
private val S1 = arrayOf(1, 2).map { it }.toSet()
fun f(e: ET) = S1.contains(e.sort)
fun g(e: ET) = listOf(1, 2).contains(e.sort)
fun k(e: ET, l: MutableMap<ET, String>) = l[e.up()]
class T { val m: MutableMap<ET, String> by lazy { java.util.concurrent.ConcurrentHashMap<ET, String>() }; fun k(e: ET) = m[e.up()] }
class T2 { val m = java.util.concurrent.ConcurrentHashMap<ET, String>(); fun k(e: ET) = m[e.up()] ; fun k(e: String) = java.util.Collections.newSetFromMap(java.util.WeakHashMap<String, Boolean>()).contains(e) }
fun box() = if (f(ET())) "OK" else "no"
// FILE: ET.java
public class ET { public int getSort() { return 1; } public ET up() { return null; } }
