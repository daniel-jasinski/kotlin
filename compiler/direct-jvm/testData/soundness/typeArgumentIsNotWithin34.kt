// K2: type argument is not within its bounds: type parameter 'T (of class Obs<T : Comparable<T!>>)' must be subtype of 'Comparable<String?>', b...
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
// FILE: main.kt
import jv.*
class O : Obs<String?>() { override fun get(): String? = null }
class P<T> : Obs<T>() { override fun get(): T = TODO() }
class Q : Obs<String>() { override fun get(): String = "q"; override fun some(): String? = null; override fun put(t: String?) {} }
fun main() { println(O().get()); println(Q().some()) }
