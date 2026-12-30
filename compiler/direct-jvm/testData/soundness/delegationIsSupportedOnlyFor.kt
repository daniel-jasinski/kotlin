// K2: delegation is supported only for interfaces.
// FILE: j/A.java
package j;
public @interface A { String value(); }
// FILE: main.kt
class X(val a: j.A) : j.A by a
fun main() {}
