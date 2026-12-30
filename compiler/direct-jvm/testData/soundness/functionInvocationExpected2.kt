// K2: function invocation 'isV()' expected.
// FILE: j/A.java
package j;
public class A { public void isV() {} }
// FILE: main.kt
fun main() { println(j.A().isV) }
