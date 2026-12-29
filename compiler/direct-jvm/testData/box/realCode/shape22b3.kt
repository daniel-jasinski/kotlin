// FILE: a.kt
fun f(a: J<out CharSequence>, b: KD) { E.X.on(b, "", 1); E.Y.on(b, a, listOf()) ; E.Z.on(b, mapOf()) }
open class KE; class KD : KE()
fun box() = "OK"
// FILE: J.java
public class J<T> { }
// FILE: D3.java
import org.jetbrains.annotations.*;
public class D3<E extends KE, A, B> { static <E extends KE, A, B> D3<E, A, B> create() { return new D3<E, A, B>(); } public String on(@NotNull E e, @NotNull A a, @NotNull B b) { return ""; } }
// FILE: D2.java
import org.jetbrains.annotations.*;
public class D2<E extends KE, A> { public String on(@NotNull E e, @NotNull A a) { return ""; } }
// FILE: E.java
import java.util.*;
public interface E { D3<KE, String, Integer> X = D3.create(); D3<KD, J<? extends CharSequence>, Collection<String>> Y = D3.create(); D2<KD, Map<J<String>, Collection<String>>> Z = new D2<>(); }
