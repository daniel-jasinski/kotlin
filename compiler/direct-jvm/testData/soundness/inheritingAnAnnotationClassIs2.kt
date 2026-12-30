// K2: inheriting an annotation class is prohibited.
// FILE: j/A.java
package j;
public @interface A { String value(); }
// FILE: main.kt
class X : j.A { override val value: String get() = "" }
fun main() {}
