// WITH_STDLIB
// MODULE: lib
// FILE: j/Sinks.java
package j;
import java.util.*;

public class Sinks {
    public static <T> void add(Collection<? super T> c, T t) { c.add(t); }
    public static void put(Map<String, ? super Integer> m) { m.put("n", 1); }
    public static void keys(Map<? super String, Integer> m) { m.put("k", 2); }
    public static String first(Iterable<? super String> i) { return String.valueOf(i.iterator().next()); }
    public static String next(Iterator<? super String> i) { return String.valueOf(i.next()); }
    public static List<? super Integer> numbers() { return new ArrayList<Number>(List.of(1, 2)); }
    public static void sort(Comparator<? super String> c, List<String> l) { l.sort(c); }
    public static <T> void feed(kotlin.jvm.functions.Function1<? super T, String> f, T t, List<? super String> out) { out.add(f.invoke(t)); }
}

// MODULE: main(lib)
// FILE: main.kt
import j.Sinks

fun box(): String {
    val any = mutableListOf<Any>()
    Sinks.add(any, "a")
    Sinks.add(any, 1)
    val queue = ArrayDeque<String>()
    java.util.Collections.addAll(queue, *arrayOf("b", "c"))
    val m = mutableMapOf<String?, Any?>()
    Sinks.put(m)
    val k = mutableMapOf<CharSequence, Int>()
    Sinks.keys(k)
    val n = Sinks.numbers()
    n.add(3)
    val l = mutableListOf("z", "y")
    Sinks.sort(compareBy { it.length }, l)
    Sinks.feed({ x: Any -> "f$x" }, 5, any)
    val all = "$any $queue $m $k ${Sinks.first(listOf(1))} ${Sinks.next(listOf("i").iterator())} $n $l"
    return if (all == "[a, 1, f5] [b, c] {n=1} {k=2} 1 i [1, 2, 3] [z, y]") "OK" else all
}
