// WITH_STDLIB
// MODULE: lib
// FILE: nsok1/j/C.java
package nsok1.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok1/j/I.java
package nsok1.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok1/j/N.java
package nsok1.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok1/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok1.j;
// FILE: nsok2/j/C.java
package nsok2.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok2/j/I.java
package nsok2.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok2/j/N.java
package nsok2.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok2/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok2.j;
// FILE: nsok3/j/C.java
package nsok3.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok3/j/I.java
package nsok3.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok3/j/N.java
package nsok3.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok3/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok3.j;
// FILE: nsok4/j/C.java
package nsok4.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok4/j/I.java
package nsok4.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok4/j/N.java
package nsok4.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok4/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok4.j;
// FILE: nsok5/j/C.java
package nsok5.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok5/j/I.java
package nsok5.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok5/j/N.java
package nsok5.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok5/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok5.j;
// FILE: nsok6/j/C.java
package nsok6.j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: nsok6/j/I.java
package nsok6.j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: nsok6/j/N.java
package nsok6.j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: nsok6/j/package-info.java
@org.jspecify.annotations.NullMarked package nsok6.j;
// FILE: org/jspecify/annotations/Nullable.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE_USE}) public @interface Nullable {}
// FILE: org/jspecify/annotations/NonNull.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE_USE}) public @interface NonNull {}
// FILE: org/jspecify/annotations/NullMarked.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.PACKAGE, ElementType.MODULE}) public @interface NullMarked {}
// FILE: org/jspecify/annotations/NullUnmarked.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.PACKAGE, ElementType.MODULE}) public @interface NullUnmarked {}
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: nsok1/main.kt
package nsok1
import nsok1.j.*
fun main() { val c = C("a"); val s: String = c.get(); println(s + c.maybe()?.length); println(C.id("x").length); println(C.list(1)[0] + 1); println(C.nlist(null)); println(C.s("q")); println(C.ns(null)?.length)
 println(C.raw(listOf(1))); println(C.raw(mutableListOf(1)).size); println(C.rawClass().name); for (x in C.star()) println(x); val m = C.map(); println(m["a"]); println(C.fn<String, Int> { it.length }.apply("abc")); println(C.join("a", "b"))
 println(c.f.length); println(c.g?.length); println(c.arr[0].length) }
// FILE: nsok1/log.kt
package nsok1
fun println(x: Any?) = log.line(x)
// FILE: nsok2/main.kt
package nsok2
import nsok2.j.*
fun main() { val n = N<String?>(null); println(n.get()?.length); println(N("a").get().length); println(C.make(StringBuilder::class.java).append(1)) }
// FILE: nsok2/log.kt
package nsok2
fun println(x: Any?) = log.line(x)
// FILE: nsok3/main.kt
package nsok3
import nsok3.j.*
class K : I<String> { override fun one(t: String): String = t; override fun two(s: String, t: String?): String? = t }
fun main() { val i: I<String> = K(); println(i.one("a").length); println(i.two("a", null)) }
// FILE: nsok3/log.kt
package nsok3
fun println(x: Any?) = log.line(x)
// FILE: nsok4/main.kt
package nsok4
import nsok4.j.*
fun main() { try { val s = C.bad(); println(s) } catch (e: NullPointerException) { println("npe " + e.message) }; try { println(C.bad().length) } catch (e: NullPointerException) { println("npe2") }
 try { val s: String = C.bad(); println(s) } catch (e: NullPointerException) { println("npe3 " + e.message) }; try { val s: String? = C.bad(); println(s) } catch (e: NullPointerException) { println("npe4 " + e.message) }
 val f = { C.bad() }; try { println(f()) } catch (e: NullPointerException) { println("npe5 " + e.message) } }
// FILE: nsok4/log.kt
package nsok4
fun println(x: Any?) = log.line(x)
// FILE: nsok5/main.kt
package nsok5
import nsok5.j.*
fun <T : Any> g(t: T): T = C.id(t)
fun <T> h(t: T): T = N(t).get()
class D<T : Any>(t: T) : C<T>(t) { override fun get(): T = super.get(); fun l(): List<T> = C.list(super.get()) }
fun main() { println(g("a")); println(h<String?>(null)); println(D(1).get() + 1); println(D(1).l()) }
// FILE: nsok5/log.kt
package nsok5
fun println(x: Any?) = log.line(x)
// FILE: nsok6/main.kt
package nsok6
import nsok6.j.*
fun main() { val l = C.list("a"); l.add("b"); println(l); val r = C.raw(mutableListOf("a")); println(r); val x = C.id(C.list(3)); println(x[0]); val b = if (l.isEmpty()) C.s("e") else null; println(b?.length); println(listOf(C.s("a"), C.ns(null))); println("${C.s("t")}!") }
// FILE: nsok6/log.kt
package nsok6
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("nsok1", "anull\n1\n2\n[null]\nq\nnull\n[1]\n1\njava.lang.String\n1\na\nnull\n3\na,b\n1\nnull\n1\n") { nsok1.main() } +
        gives("nsok2", "null\n1\n1\n") { nsok2.main() } +
        gives("nsok3", "1\nnull\n") { nsok3.main() } +
        gives("nsok4", "npe bad(...) must not be null\nnpe2\nnpe3 bad(...) must not be null\nnull\nnull\n") { nsok4.main() } +
        gives("nsok5", "a\nnull\n2\n[1]\n") { nsok5.main() } +
        gives("nsok6", "[a, b]\n[a]\n3\nnull\n[a, null]\nt!\n") { nsok6.main() }
    return failed.ifEmpty { "OK" }
}
