// FILE: E.java
import java.util.*;
import org.jetbrains.annotations.*;
public interface E { 
 class D1<P extends CharSequence, A> { @NotNull public String on(@NotNull P e, @NotNull A a) { return e + "" + a; } public String o2(P e, A a) { return ""; } }
 class D2<P extends CharSequence, A, B> { @NotNull public String on(@NotNull P e, @NotNull A a, @NotNull B b) { return e + "" + a + b; } }
 D1<CharSequence, Collection<Object>> R = new D1<>();
 D1<CharSequence, Collection<? extends List<?>>> R2 = new D1<>();
 D2<CharSequence, Set<String>, Set<String>> R3 = new D2<>();
 D2<CharSequence, Integer, List<Number>> R4 = new D2<>();
}
// FILE: a.kt
fun h(l: MutableSet<String>) = E.R3.on("a", l, l)
// FILE: box.kt
fun box() = "OK"
