// K2: overload resolution ambiguity between a primitive and a boxed parameter.
// FILE: J.java
public class J { public static void f(long x) {} public static void f(Integer x) {} }
// FILE: a.kt
fun f() = J.f(1)
