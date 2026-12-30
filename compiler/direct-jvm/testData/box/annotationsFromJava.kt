// WITH_STDLIB
// MODULE: lib
// FILE: anna1/j/A.java
package anna1.j;
import java.lang.annotation.*;
public @interface A { String value() default ""; int[] n() default {}; Class<?> c() default Object.class; RetentionPolicy r() default RetentionPolicy.CLASS; }
// FILE: anna1/j/I.java
package anna1.j;
public interface I {
  @A("x") @R("r") @Deprecated void m(@R("p") String s);
  @T String t();
  @org.jspecify.annotations.Nullable String u();
  @A(n = {1, 2}, c = String.class, r = java.lang.annotation.RetentionPolicy.SOURCE) int getX();
  @A default int d(@A("q") int p) { return p; }
  @SuppressWarnings("unchecked") @SafeVarargs static void no(String... s) {}
}
// FILE: anna1/j/R.java
package anna1.j;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) public @interface R { String value(); }
// FILE: anna1/j/T.java
package anna1.j;
import java.lang.annotation.*;
@Target({ElementType.TYPE_USE, ElementType.METHOD}) @Retention(RetentionPolicy.RUNTIME) public @interface T {}
// FILE: anna2/j/C.java
package anna2.j;
import java.lang.annotation.*;
@Retention(RetentionPolicy.CLASS) public @interface C { Class<?> value() default Object.class; R[] rs() default {}; }
// FILE: anna2/j/I.java
package anna2.j;
import org.jetbrains.annotations.*;
public interface I {
  @C @NotNull String a(@NotNull @R(value = "z", l = 5) String s, @Nullable String t, int i);
  @C(rs = {@R("1"), @R("2")}) void b();
  @Deprecated(since = "1", forRemoval = true) void c();
  @Contract("null -> null") @Nullable String d(@Nullable String s);
}
// FILE: anna2/j/R.java
package anna2.j;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) public @interface R { String value(); long l() default 1; }
// FILE: acy8/j/A.java
package acy8.j;
public @interface A { String[] value(); Class<?> k(); Class<? extends Number>[] c(); int n(); }
// FILE: kja1/j/A.java
package kja1.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja2/j/A.java
package kja2.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja3/j/A.java
package kja3.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja4/j/A.java
package kja4.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja5/j/A.java
package kja5.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja6/j/A.java
package kja6.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja7/j/A.java
package kja7.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja8/j/A.java
package kja8.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: kja9/j/A.java
package kja9.j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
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
// FILE: anna1/main.kt
package anna1
import anna1.j.*
class K(i: I) : I by i
fun main() { for (m in K::class.java.declaredMethods.sortedBy { it.name }) println("$m ${m.annotations.toList()} ${m.parameterAnnotations.map { it.toList() }}") }
// FILE: anna1/log.kt
package anna1
fun println(x: Any?) = log.line(x)
// FILE: anna2/main.kt
package anna2
import anna2.j.*
class K(i: I) : I by i
abstract class L(private val i: I) : I by i
fun main() { for (m in K::class.java.declaredMethods.sortedBy { it.name }) println("$m ${m.annotations.toList()} ${m.parameterAnnotations.map { it.toList() }}") }
// FILE: anna2/log.kt
package anna2
fun println(x: Any?) = log.line(x)
// FILE: anna3/main.kt
package anna3
interface I { fun a(): String }
interface J { val p: Int }
class M<T>(l: List<T>) : Iterable<T> by l.toList()
class K(i: I, private val j: J) : I by i, J by j
class L(i: I) : I by mk(i)
fun mk(i: I) = i
fun main() { for (c in listOf(K::class.java, L::class.java)) for (f in c.declaredFields) println("$f ${f.isSynthetic}") }
// FILE: anna3/log.kt
package anna3
fun println(x: Any?) = log.line(x)
// FILE: acy8/main.kt
package acy8
fun f(a: acy8.j.A) = a.value
fun g(a: acy8.j.A) = a.k
fun h(a: acy8.j.A) = a.c
fun g2(a: acy8.j.A) = a.k.java
fun h2(a: acy8.j.A) = a.c.map { it.java }
fun g3(a: acy8.j.A?) = a?.k
fun n(a: acy8.j.A?) = a?.n
fun q() = acy8.j.A::n
fun q2(a: acy8.j.A) = a::k
fun main() {}
// FILE: acy8/log.kt
package acy8
fun println(x: Any?) = log.line(x)
// FILE: kja1/main.kt
package kja1
fun g2(a: kja1.j.A) = a.k.java
// FILE: kja2/main.kt
package kja2
fun g2(a: kja2.j.A) = a.m.java
// FILE: kja3/main.kt
package kja3
fun g2(a: kja3.j.A) = a.s.java
// FILE: kja4/main.kt
package kja4
fun g2(a: kja4.j.A) = a.c[0]
// FILE: kja5/main.kt
package kja5
fun g2(a: kja5.j.A) = a.c.map { it.java }
// FILE: kja6/main.kt
package kja6
fun g2(a: kotlin.reflect.KClass<out Number>) = a.java
// FILE: kja7/main.kt
package kja7
fun g2(a: kja7.j.A) = a.m.javaObjectType
// FILE: kja8/main.kt
package kja8
fun g2(a: kja8.j.A) = a.m.simpleName
// FILE: kja9/main.kt
package kja9
fun g2(a: kja9.j.A): Class<out Number> = a.m.java
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("anna1", "public int anna1.K.getX() [] []\npublic void anna1.K.m(java.lang.String) [@anna1.j.R(\"r\"), @kotlin.Deprecated(level=WARNING, replaceWith=@kotlin.ReplaceWith(expression=\"\", imports={}), message=\"Deprecated in Java\")] [[@anna1.j.R(\"p\")]]\npublic java.lang.String anna1.K.t() [@anna1.j.T()] []\npublic java.lang.String anna1.K.u() [] []\n") { anna1.main() } +
        gives("anna2", "public java.lang.String anna2.K.a(java.lang.String,java.lang.String,int) [] [[@anna2.j.R(l=5L, value=\"z\")], [], []]\npublic void anna2.K.b() [] []\npublic void anna2.K.c() [@kotlin.Deprecated(level=WARNING, replaceWith=@kotlin.ReplaceWith(expression=\"\", imports={}), message=\"Deprecated in Java\")] []\npublic java.lang.String anna2.K.d(java.lang.String) [] [[]]\n") { anna2.main() } +
        gives("anna3", "private final anna3.I anna3.K.\$\$delegate_0 true\nprivate final anna3.J anna3.K.j false\nprivate final anna3.I anna3.L.\$\$delegate_0 true\n") { anna3.main() } +
        gives("acy8", "") { acy8.main() }
    return failed.ifEmpty { "OK" }
}
