// WITH_STDLIB
// MODULE: lib
// FILE: jv/Obs.java
package jv;
import org.checkerframework.checker.nullness.qual.*;
import java.util.*;
public abstract class Obs<@NonNull T> {
  public abstract T get();
  public T some() { return null; }
  public static <@NonNull T> Obs<T> just(@NonNull T x) { return new Obs<T>() { public T get() { return x; } }; }
  public static <@NonNull T> Obs<T> of(T x) { return new Obs<T>() { public T get() { return x; } }; }
  public <@NonNull R> Obs<R> map(R r) { return of(r); }
  public void put(T t) {}
  public List<@NonNull T> list() { return new ArrayList<>(); }
  public @Nullable T maybe() { return null; }
}
// FILE: org/checkerframework/checker/nullness/qual/NonNull.java
package org.checkerframework.checker.nullness.qual;
import java.lang.annotation.*;
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE, ElementType.TYPE_PARAMETER}) @Retention(RetentionPolicy.CLASS) public @interface NonNull {}
// FILE: org/checkerframework/checker/nullness/qual/Nullable.java
package org.checkerframework.checker.nullness.qual;
import java.lang.annotation.*;
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE, ElementType.TYPE_PARAMETER}) @Retention(RetentionPolicy.CLASS) public @interface Nullable {}
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: tpca2/main.kt
package tpca2
import jv.*
fun f(x: Obs<String>): String? { val y: String = x.some(); return y }
fun main() { println(try { f(Obs.of("a")) } catch (e: NullPointerException) { "npe" }) }
// FILE: tpca2/log.kt
package tpca2
fun println(x: Any?) = log.line(x)
// FILE: tpcb1/main.kt
package tpcb1
import jv.*
fun f(x: Obs<String>) = x.list()
fun main() { println(f(Obs.of("a")).size); val y: List<String> = f(Obs.of("b")); println(y) }
// FILE: tpcb1/log.kt
package tpcb1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("tpca2", "npe\n") { tpca2.main() } +
        gives("tpcb1", "0\n[]\n") { tpcb1.main() }
    return failed.ifEmpty { "OK" }
}
