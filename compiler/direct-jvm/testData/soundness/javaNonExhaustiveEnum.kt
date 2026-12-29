// K2: 'when' expression must be exhaustive.
// FILE: E.java
public enum E { A, B }
// FILE: a.kt
fun f(e: E) = when (e) { E.A -> 1 }
