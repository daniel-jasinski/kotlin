// WITH_STDLIB
// WITH_REFLECT
// FILE: Raw.java
import java.util.*;

public class Raw {
    public static class Node<T extends Comparable<T>, L extends List<T>> {
        public T value;
        public L values;
        public Node(T value, L values) { this.value = value; this.values = values; }
        public L all() { return values; }
        public Map<String, T> named() { return new HashMap<>(Collections.singletonMap("n", value)); }
        public T getFirst() { return value; }
    }

    public static class Self<S extends Self<S>> {
        public S self() { return (S) this; }
    }

    public static class Below extends Node {
        public Below() { super("b", new ArrayList(Arrays.asList("b", "c"))); }
    }

    public static Node make() { return new Node("a", new ArrayList(Arrays.asList("a"))); }
    public static Self self() { return new Self(); }
    public static List list() { return Arrays.asList(1, "x"); }
    public static int count(List list) { return list.size(); }
}

// FILE: test.kt
import kotlin.reflect.jvm.javaMethod

class Marked { annotation class In(val s: String); annotation class Out(vararg val all: In, @get:JvmName("given") val name: String = "d") }

@Marked.Out(Marked.In("x"), Marked.In("y"), name = "n") class Noted

class Color(val v: Int)

/** The parameter hides the class, which is no value. */
fun named(Color: Int): Int = Color + 1

fun made() = Raw.make()
fun listed() = Raw.list()

fun box(): String {
    val node = made()
    val first: Any = node.value
    val all: List<Any?> = node.all()
    if (first != "a" || all != listOf("a") || node.first != "a" || node.named()["n"] != "a") return "raw: $first $all"
    val below = Raw.Below()
    if (below.all().size != 2 || below.value != "b" || below.named().size != 1) return "below: ${below.all()}"
    if (Raw.self().self() !is Raw.Self<*>) return "self"
    if (listed().map { it.toString() } != listOf("1", "x") || Raw.count(listed()) != 2) return "list"
    if (::listed.javaMethod!!.genericReturnType != List::class.java) return "signature: ${::listed.javaMethod!!.genericReturnType}"
    val out = Noted::class.java.getAnnotation(Marked.Out::class.java)
    if (out.name != "n" || out.all.map { it.s } != listOf("x", "y")) return "annotation: $out"
    if (named(1) != 2 || Color(3).v != 3) return "named"
    return "OK"
}
