// WITH_STDLIB
// FILE: J.java
public class J {
    public static <K> K id(K k) { return k; }
    public static <K> java.util.List<K> list(K k) { return java.util.Arrays.asList(k); }
}
// FILE: Invariant.java
public class Invariant<T> {}
// FILE: Generic.java
public class Generic<T> { public Invariant<String> getInvariant() { return new Invariant<>(); } public java.util.List<String> names() { return java.util.Arrays.asList("a", "b"); } }
// FILE: Box.java
public class Box<T extends Generic> { public T raw = (T) new Generic(); }
// FILE: a.kt
fun plus(n: Number) = n.toInt() + 1
fun sum(l: List<Number>) = l.sumOf { it.toInt() }

fun some(n: Number?): Int = plus(J.id(n) ?: 1) + plus(if (n == null) 5 else J.id(n)) + plus(J.id(J.id(3)))

fun raw(b: Box<*>): String {
    val r = b.raw
    val i: Invariant<String> = r.getInvariant()
    val names: List<String> = b.raw.names()
    return names.joinToString("") + (i as Any).javaClass.simpleName
}

fun box(): String {
    if (some(null) != 2 + 6 + 4) return "null: ${some(null)}"
    if (some(2) != 3 + 3 + 4) return "value: ${some(2)}"
    if (sum(J.list(4)) != 4) return "list"
    return if (raw(Box<Generic<*>>()) == "abInvariant") "OK" else raw(Box<Generic<*>>())
}
