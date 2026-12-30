// K2: platform declaration clash: The following declarations have the same JVM signature (f(LBox;)Ljava/util/List;):
// FILE: j/A.java
package j;
public @interface A { Class<? extends Number>[] c(); Class<?> k(); Class<? extends Number> m(); Class<String> s(); }
// FILE: main.kt
class Box<T : Any>(val t: T) { val <Q> Box<Q & Any>.w: List<Q> get() = listOf(t) ; }
val <Q> Box<Q & Any>.v: List<Q> get() = listOf(t)
class Cx<T>(val t: T)
val <Q> Cx<Q & Any>.v: List<Q> get() = listOf(t)
fun f(a: Box<out Number>) = a.v
fun f(a: Box<*>) = a.v
fun h(a: Cx<out Number>) = a.v
