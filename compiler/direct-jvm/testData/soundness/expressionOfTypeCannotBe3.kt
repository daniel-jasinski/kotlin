// K2: expression 'value' of type 'String' cannot be invoked as a function. Function 'invoke()' is not found.
// FILE: j/A.java
package j;
public @interface A { String value() default "d"; }
// FILE: main.kt
fun f(a: j.A) = a.value()
fun main() {}
