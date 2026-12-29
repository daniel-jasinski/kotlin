// K2: 'run' in 'J' is final and cannot be overridden.
// FILE: J.java
public class J { public final void run() {} }
// FILE: a.kt
class K : J() { override fun run() {} }
