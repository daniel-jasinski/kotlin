// K2: cannot access 'near': it is package-private in 'p.J'.
// FILE: p/J.java
package p;
public class J { void near() {} }
// FILE: a.kt
import p.J
fun f(j: J) = j.near()
