// WITH_STDLIB
// MODULE: lib
// FILE: deld2/j/I.java
package deld2.j;
import org.jetbrains.annotations.*;
public interface I<T> { @NotNull String a(@NotNull String s, String t); @NotNull T g(@NotNull T t); T h(T t); @NotNull java.util.List<String> l(); }
// FILE: deld3/j/I.java
package deld3.j;
@org.jspecify.annotations.NullMarked public interface I<T> { String a(String s, @org.jspecify.annotations.Nullable String t); T g(T t); java.util.List<String> l(); int n(int i); }
// FILE: del2e1/j/I.java
package del2e1.j;
import org.jetbrains.annotations.*;
public class I<T> { @NotNull public T g() { return null; } public T h() { return null; } @NotNull public static <Y> Y s() { return null; } }
// FILE: del2e1/j/N.java
package del2e1.j;
@org.jspecify.annotations.NullMarked public class N<T> { public T g() { return null; } public static <Y> Y s() { return null; } public static <Y extends @org.jspecify.annotations.Nullable Object> Y n() { return null; } public T f; }
// FILE: del3e1/j/I.java
package del3e1.j;
import org.jetbrains.annotations.*;
public class I { @NotNull public static Integer z() { return null; } public static Integer y() { return null; } @NotNull public Integer w; @NotNull public static <T> T t() { return null; } @NotNull public static Boolean b() { return null; } }
// FILE: del3e1/j/N.java
package del3e1.j;
@org.jspecify.annotations.NullMarked public class N<T> { public T g() { return null; } public Integer w; }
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
// FILE: deld1/main.kt
package deld1
interface I { fun a(s: String, n: String?): String; val p: String; fun <T> g(t: T): T; fun l(x: List<String>): Any }
class K(i: I) : I by i
fun main() {}
// FILE: deld1/log.kt
package deld1
fun println(x: Any?) = log.line(x)
// FILE: deld2/main.kt
package deld2
class K(i: deld2.j.I<String>) : deld2.j.I<String> by i
class M<X>(i: deld2.j.I<X>) : deld2.j.I<X> by i
class O(i: deld2.j.I<Int>) : deld2.j.I<Int> by i
fun main() {}
// FILE: deld2/log.kt
package deld2
fun println(x: Any?) = log.line(x)
// FILE: deld3/main.kt
package deld3
class K(i: deld3.j.I<String>) : deld3.j.I<String> by i
class O(i: deld3.j.I<Int>) : deld3.j.I<Int> by i
fun main() {}
// FILE: deld3/log.kt
package deld3
fun println(x: Any?) = log.line(x)
// FILE: del2e1/main.kt
package del2e1
import del2e1.j.*
fun t(n: String, f: () -> Any?) { println(n + " " + try { "" + f() } catch (e: Throwable) { e.javaClass.simpleName + " " + (e.message ?: "") }) }
fun <X : Any> a(i: I<X>): X = i.g()
fun <X> b(i: I<X>): X = i.g()
fun <X : Any> c(i: I<X>): X = i.h()
fun <X : Any> d(i: N<X>): X = i.g()
fun <X : Any> e(): X = N.s<X>()
fun <X> e2(): X = N.n<X>()
fun f(i: N<String>): String = i.g()
fun f2(i: N<String>): Any = i.g()
fun g(): String = N.s<String>()
fun g2(): String { val x = N.s<String>(); return x }
fun g3(): String { val x: String = N.s<String>(); return x }
fun h(i: N<Int>): Int = i.g()
fun k(i: N<String>): String = i.f
fun <X : Any> l(i: N<X>): X = i.f
fun <X : Any> m(i: N<X>): List<X> = listOf(i.g())
fun <X : CharSequence> n(i: N<X>): Int = i.g().length
fun main() { val i = I<String>(); val n = N<String>(); t("a") { a(i) }; t("b") { b(i) }; t("c") { c(i) }; t("d") { d(n) }; t("e") { e<String>() }; t("e2") { e2<String>() }; t("f") { f(n) }; t("f2") { f2(n) }; t("g") { g() }; t("g2") { g2() }; t("g3") { g3() }
 t("h") { h(N<Int>()) }; t("k") { k(n) }; t("l") { l(n) }; t("m") { m(n) }; t("n") { n(n) } }
// FILE: del2e1/log.kt
package del2e1
fun println(x: Any?) = log.line(x)
// FILE: del3e1/main.kt
package del3e1
import del3e1.j.*
fun t(n: String, f: () -> Any?) { println(n + " " + try { "" + f() } catch (e: Throwable) { e.javaClass.simpleName + " " + (e.message ?: "") }) }
fun a(): Int = I.z()
fun b(): Int { val x = I.z(); return x }
fun c(): Int = I.y()
fun d(i: I): Int = i.w
fun e(i: N<Int>): Int = i.w
fun f(i: N<Int>): Int = i.g() + 1
fun g(): Int = I.z() + 1
fun h(): Int = I.t<Int>()
fun k(): Boolean = if (I.b()) true else false
fun l(i: N<Boolean>): Boolean = i.g() && true
fun m(i: N<Int>): Any = i.g()
fun n(i: N<Int>): Int? = i.g()
fun o(i: N<Int>): Long = i.g().toLong()
fun p(i: N<Int>): Boolean = i.g() == 1
fun q(i: N<Int>) { val x: Int = i.g(); }
fun r(i: N<Long>): List<Long> = listOf(i.g())
fun s(i: Int) = i
fun u(i: N<Int>): Int = s(i.g())
fun v(i: N<Int>) { var x = 0; x = i.g(); x += i.g() }
fun main() { t("a") { a() }; t("b") { b() }; t("c") { c() }; t("d") { d(I()) }; t("e") { e(N()) }; t("f") { f(N()) }; t("g") { g() }; t("h") { h() }; t("k") { k() }; t("l") { l(N()) }; t("m") { m(N()) }; t("n") { n(N()) }; t("o") { o(N()) }; t("p") { p(N()) }; t("q") { q(N()) }; t("r") { r(N()) }; t("u") { u(N()) }; t("v") { v(N()) } }
// FILE: del3e1/log.kt
package del3e1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("deld1", "") { deld1.main() } +
        gives("deld2", "") { deld2.main() } +
        gives("deld3", "") { deld3.main() } +
        gives("del2e1", "a NullPointerException g(...) must not be null\nb null\nc NullPointerException h(...) must not be null\nd NullPointerException g(...) must not be null\ne NullPointerException s(...) must not be null\ne2 null\nf NullPointerException g(...) must not be null\nf2 NullPointerException g(...) must not be null\ng NullPointerException s(...) must not be null\ng2 NullPointerException s(...) must not be null\ng3 NullPointerException s(...) must not be null\nh NullPointerException g(...) must not be null\nk NullPointerException f must not be null\nl NullPointerException f must not be null\nm [null]\nn NullPointerException Cannot invoke \"java.lang.CharSequence.length()\" because the return value of \"del2e1.j.N.g()\" is null\n") { del2e1.main() } +
        gives("del3e1", "a NullPointerException z(...) must not be null\nb NullPointerException z(...) must not be null\nc NullPointerException y(...) must not be null\nd NullPointerException w must not be null\ne NullPointerException w must not be null\nf NullPointerException Cannot invoke \"java.lang.Number.intValue()\" because the return value of \"del3e1.j.N.g()\" is null\ng NullPointerException Cannot invoke \"java.lang.Integer.intValue()\" because the return value of \"del3e1.j.I.z()\" is null\nh NullPointerException t(...) must not be null\nk NullPointerException Cannot invoke \"java.lang.Boolean.booleanValue()\" because the return value of \"del3e1.j.I.b()\" is null\nl NullPointerException Cannot invoke \"java.lang.Boolean.booleanValue()\" because the return value of \"del3e1.j.N.g()\" is null\nm NullPointerException g(...) must not be null\nn null\no NullPointerException Cannot invoke \"java.lang.Number.intValue()\" because the return value of \"del3e1.j.N.g()\" is null\np false\nq NullPointerException g(...) must not be null\nr [null]\nu NullPointerException g(...) must not be null\nv NullPointerException g(...) must not be null\n") { del3e1.main() }
    return failed.ifEmpty { "OK" }
}
