// K2: inapplicable candidate(s): static fun <T : Any> of(p0: T): Obs<T>!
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
fun main() { println(Obs.of<String>("s").some()); println(Obs.of<String?>("s").some()?.length) ; println(Obs.of("s").some()) }
