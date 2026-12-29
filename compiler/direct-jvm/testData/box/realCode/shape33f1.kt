// FILE: E.java
import java.util.*;
import org.jetbrains.annotations.*;
public interface E { 
 class D1<P extends CharSequence, A> { @NotNull public String on(@NotNull P e, @NotNull A a) { return e + "" + a; } }
 class D2<P extends CharSequence, A, B> { @NotNull public String on(@NotNull P e, @NotNull A a, @NotNull B b) { return e + "" + a + b; } }
 D1<CharSequence, Collection<Object>> R = new D1<>();
 D1<CharSequence, Collection<? extends List<?>>> R2 = new D1<>();
 D2<CharSequence, Set<String>, Set<String>> R3 = new D2<>();
 D2<CharSequence, Integer, List<Number>> R4 = new D2<>();
}
// FILE: a.kt
fun f(l: List<Any>) = E.R.on("a", l)
fun g(l: List<Any>) = E.R.on("a", listOf(l, l))
fun h(l: Set<String>) = E.R3.on("a", l, l)
fun k(l: List<Number>) = E.R4.on("a", l.size, l)
fun m(l: Collection<List<*>>) = E.R2.on("a", l)
fun box() = if (f(listOf(1)) + g(listOf(1)) + h(setOf("x")) + k(listOf(2)) + m(listOf(listOf(1))) == "a[1]a[[1], [1]]a[x][x]a1[2]a[[1]]") "OK" else f(listOf(1)) + g(listOf(1)) + h(setOf("x")) + k(listOf(2))
