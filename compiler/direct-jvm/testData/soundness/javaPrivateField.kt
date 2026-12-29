// K2: cannot access 'secret': it is private in 'J'.
// FILE: J.java
public class J { private int secret = 1; }
// FILE: a.kt
fun f(j: J) = j.secret
