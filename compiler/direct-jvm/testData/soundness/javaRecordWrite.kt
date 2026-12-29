// K2: 'val' cannot be reassigned.
// FILE: R.java
public record R(int x) {}
// FILE: a.kt
fun f(r: R) { r.x = 2 }
