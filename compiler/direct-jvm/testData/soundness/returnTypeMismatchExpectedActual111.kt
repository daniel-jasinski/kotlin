// K2: return type mismatch: expected 'Class<*>', actual 'KClass<*>'.
// FILE: j/A.java
package j;
public @interface A { String[] value(); Class<?> k(); }
// FILE: main.kt
fun g(a: j.A): Class<*> = a.k
fun main() {}
