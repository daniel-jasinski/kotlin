// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
// FILE: jv/Obs.java
package jv;
import org.jspecify.annotations.*;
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
// FILE: main.kt
import jv.*
fun <T> f(x: T) = Obs.just(x)
