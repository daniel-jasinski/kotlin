// A Java collection that overrides members with a narrower result than the one Kotlin's superclass bridge has.

// FILE: Words.java
import java.util.*;

public class Words extends ArrayList<String> {
    @Override public String remove(int index) { return "at" + index; }
    @Override public boolean remove(Object o) { return "x".equals(o); }
    @Override public boolean contains(Object o) { return true; }
}

// FILE: Ages.java
import java.util.*;

public class Ages extends HashMap<String, Integer> {
    @Override public Integer get(Object key) { return 42; }
}

// FILE: main.kt
class More : Words()
class Older : Ages() { override fun containsKey(key: String): Boolean = key == "k" }

fun box(): String {
    val m = More()
    if (m.removeAt(3) != "at3" || !m.remove("x") || m.remove("y") || "z" !in m) return "list"
    val list: MutableList<String> = m
    if (list.removeAt(1) != "at1" || (m as java.util.List<String>).size != 0) return "as a list"
    val a = Older()
    return if (a["q"] == 42 && a.containsKey("k") && !a.containsKey("q")) "OK" else "map"
}
