// WITH_STDLIB
// MODULE: lib
// FILE: io/reactivex/rxjava3/annotations/NonNull.java
package io.reactivex.rxjava3.annotations;
import java.lang.annotation.*;
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE, ElementType.TYPE_PARAMETER}) @Retention(RetentionPolicy.CLASS) public @interface NonNull {}
// FILE: io/reactivex/rxjava3/annotations/Nullable.java
package io.reactivex.rxjava3.annotations;
import java.lang.annotation.*;
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE, ElementType.TYPE_PARAMETER}) @Retention(RetentionPolicy.CLASS) public @interface Nullable {}
// FILE: jv/Obs.java
package jv;
import io.reactivex.rxjava3.annotations.*;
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
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: tpa2/main.kt
package tpa2
import jv.*
fun f(x: Obs<String>): String? { val y: String = x.some(); return y }
fun main() { println(try { f(Obs.of("a")) } catch (e: NullPointerException) { "npe" }) }
// FILE: tpa2/log.kt
package tpa2
fun println(x: Any?) = log.line(x)
// FILE: tpb1/main.kt
package tpb1
import jv.*
fun f(x: Obs<String>) = x.list()
fun main() { println(f(Obs.of("a")).size); val y: List<String> = f(Obs.of("b")); println(y) }
// FILE: tpb1/log.kt
package tpb1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("tpa2", "npe\n") { tpa2.main() } +
        gives("tpb1", "0\n[]\n") { tpb1.main() }
    return failed.ifEmpty { "OK" }
}
