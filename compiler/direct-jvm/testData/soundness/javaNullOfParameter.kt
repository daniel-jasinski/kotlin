// K2: argument type mismatch: actual type is 'T! (of fun <T> g)', but 'T (of fun <T> g) & Any' was expected.
// FILE: J.java
public class J { public static <K> K id(K k) { return k; } }
// FILE: a.kt
fun <T> f(n: T, m: T & Any) = m
fun <T> g(n: T) = f<T>(n, J.id(n))
fun box() = "OK"
