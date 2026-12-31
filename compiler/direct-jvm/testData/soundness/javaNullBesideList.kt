// K2: argument type mismatch: actual type is 'Number?', but 'Number' was expected.
// FILE: J.java
public class J { public static <K> K pick(K a, java.util.List<K> b) { return a; } }
// FILE: a.kt
fun f(n: Number) = n.toInt()
fun g(n: Number?, l: List<Number>) = f(J.pick(n, l))
fun box() = "OK"
