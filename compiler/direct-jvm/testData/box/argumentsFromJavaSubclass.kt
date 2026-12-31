// WITH_STDLIB
// FILE: J.java
public class J<T> extends java.util.ArrayList<T> { public T one() { return get(0); } public static class P<A, B> extends java.util.HashMap<B, A> { } public static class Q<A> extends java.util.ArrayList<java.util.List<A>> { } public static class R<A extends Number> extends java.util.ArrayList<A> { } }
// FILE: a.kt
fun <T> a(x: MutableList<T>): T? = if (x is J) x.one() else null
fun b(x: MutableList<String?>): Int { if (x is J) { x.add(null); val s: String? = x.one(); return x.size + (s?.length ?: 7) }; return -1 }
fun c(x: MutableList<String>) = when (x) { is J -> x.one().length; else -> -2 }
fun d(x: MutableMap<String, Int?>): String { if (x is J.P) { x.put("a", null); return "" + x } ; return "-" }
fun e(x: MutableList<out CharSequence>): String { if (x is J) return "" + x.one().length; return "!" }
fun k(x: MutableList<in String>): String { if (x is J) { x.add("w"); return "" + x.one() }; return "?" }
fun j(x: MutableList<Int>) = if (x is J.R) x.sum() else 0
fun m(x: Any) = (x as? MutableList<String>)?.let { (it as J).one() }
fun box(): String { val l = J<String>(); l.add("hey"); val n = J<String?>(); val r = "" + a(l) + b(n) + c(l) + d(J.P<Int?, String>()) + e(l) + k(l) + j(J.R<Int>()) + a(ArrayList<Int>()) + b(ArrayList()) + c(ArrayList()) + m(l); return if (r == "hey83{a=null}3hey0null-1-2hey") "OK" else r }
