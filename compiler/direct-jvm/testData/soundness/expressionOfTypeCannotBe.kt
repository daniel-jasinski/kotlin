// K2: expression 'x' of type 'Int' cannot be invoked as a function. Function 'invoke()' is not found.
// FILE: J.java
public @interface J { String value(); int x() default 1; }
// FILE: b.kt
fun t(j: J) = j.x()
