// K2: argument type mismatch: actual type is 'Number?', but 'Number' was expected.
// FILE: J.java
public class J { public static <K> K two(K a, K b) { return a; } }
// FILE: a.kt
fun f(n: Number) = n.toInt()
fun g(n: Number?) = f(J.two(1, n))
fun box() = "OK"
