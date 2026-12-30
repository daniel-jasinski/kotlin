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
public abstract class Obs<@NonNull T extends Comparable<T>> {
  public abstract T get();
  public T some() { return null; }
  public static <@NonNull T extends Comparable<T>> Obs<T> just(@NonNull T x) { return new Obs<T>() { public T get() { return x; } }; }
  public static <@NonNull T extends Comparable<T>> Obs<T> of(T x) { return new Obs<T>() { public T get() { return x; } }; }
  public <@NonNull R extends Comparable<R>> Obs<R> map(R r) { return of(r); }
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
// FILE: tpba2/main.kt
package tpba2
import jv.*
fun f(x: Obs<String>): String? { val y: String = x.some(); return y }
fun main() { println(try { f(Obs.of("a")) } catch (e: NullPointerException) { "npe" }) }
// FILE: tpba2/log.kt
package tpba2
fun println(x: Any?) = log.line(x)
// FILE: tpbb1/main.kt
package tpbb1
import jv.*
fun f(x: Obs<String>) = x.list()
fun main() { println(f(Obs.of("a")).size); val y: List<String> = f(Obs.of("b")); println(y) }
// FILE: tpbb1/log.kt
package tpbb1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("tpba2", "npe\n") { tpba2.main() } +
        gives("tpbb1", "0\n[]\n") { tpbb1.main() }
    return failed.ifEmpty { "OK" }
}
