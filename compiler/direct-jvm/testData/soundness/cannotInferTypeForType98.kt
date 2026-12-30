// K2: cannot infer type for type parameter 'Q'. Specify it explicitly.
// FILE: j/A.java
package j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: main.kt
class Cx<T>(val t: T)
val <Q> Cx<Q & Any>.v: List<Q> get() = listOf(t)
fun h(a: Cx<out Number?>) = a.v
