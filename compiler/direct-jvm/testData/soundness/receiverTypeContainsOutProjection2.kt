// K2: receiver type '(MutableList<out A!>..List<A!>?)' contains out projection which prohibits the use of 'fun add(element: E): Boolean'.
// FILE: j/A.java
package j;
import java.util.*;
public interface A { List<A> d(); List<? extends B> b(); }
// FILE: j/B.java
package j;
public interface B extends A { }
// FILE: main.kt
fun o1(e: j.A, z: Boolean) { val x = if (z) e.d() else e.b(); x.add(e) }
