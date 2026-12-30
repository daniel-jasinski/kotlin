// K2: initializer type mismatch: expected 'MutableList<A>', actual '(MutableList<out A!>..List<A!>?)'.
// FILE: j/A.java
package j;
import java.util.*;
public interface A { List<A> d(); List<? extends B> b(); }
// FILE: j/B.java
package j;
public interface B extends A { }
// FILE: main.kt
fun o1(e: j.A, z: Boolean) { val x: MutableList<j.A> = if (z) e.d() else e.b() }
