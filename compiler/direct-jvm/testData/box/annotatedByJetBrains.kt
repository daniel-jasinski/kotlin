// WITH_STDLIB
// MODULE: lib
// FILE: jv/Obs.java
package jv;
import org.jetbrains.annotations.*;
import java.util.*;
public abstract class Obs<@NotNull T> {
  public abstract T get();
  public T some() { return null; }
  public static <@NotNull T> Obs<T> just(@NotNull T x) { return new Obs<T>() { public T get() { return x; } }; }
  public static <@NotNull T> Obs<T> of(T x) { return new Obs<T>() { public T get() { return x; } }; }
  public <@NotNull R> Obs<R> map(R r) { return of(r); }
  public void put(T t) {}
  public List<@NotNull T> list() { return new ArrayList<>(); }
  public @Nullable T maybe() { return null; }
}
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: tpaa2/main.kt
package tpaa2
import jv.*
fun f(x: Obs<String>): String? { val y: String = x.some(); return y }
fun main() { println(try { f(Obs.of("a")) } catch (e: NullPointerException) { "npe" }) }
// FILE: tpaa2/log.kt
package tpaa2
fun println(x: Any?) = log.line(x)
// FILE: tpab1/main.kt
package tpab1
import jv.*
fun f(x: Obs<String>) = x.list()
fun main() { println(f(Obs.of("a")).size); val y: List<String> = f(Obs.of("b")); println(y) }
// FILE: tpab1/log.kt
package tpab1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("tpaa2", "npe\n") { tpaa2.main() } +
        gives("tpab1", "0\n[]\n") { tpab1.main() }
    return failed.ifEmpty { "OK" }
}
