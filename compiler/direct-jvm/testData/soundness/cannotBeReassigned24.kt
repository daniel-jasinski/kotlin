// K2: 'val' cannot be reassigned.
// FILE: j/A.java
package j;
public @interface A { String value() default "d"; }
// FILE: main.kt
fun f(a: j.A) { a.value = "x" }
fun main() {}
