// K2: type argument is not within its bounds: type parameter 'R (of fun <R : Any> map)' must be subtype of 'Any', but actual: 'String?'.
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
// FILE: main.kt
import jv.*
fun f(x: Obs<String>) = x.map<String?>(null)
fun main() { println(f(Obs.of("a")).get()) }
