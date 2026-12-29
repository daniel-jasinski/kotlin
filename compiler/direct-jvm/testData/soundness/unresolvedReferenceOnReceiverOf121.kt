// K2: unresolved reference 'length' on receiver of type 'Nothing?'.
// FILE: B.java
public class B<T> { public B(T b) { a = b; } public T a; public static <T> B<T> b(B<T> t) { return t; } }
// FILE: b.kt
fun t() { B.b(B(null)).a.length }
