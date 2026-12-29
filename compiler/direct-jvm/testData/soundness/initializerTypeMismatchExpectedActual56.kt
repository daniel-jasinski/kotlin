// K2: initializer type mismatch: expected 'String', actual 'Nothing?'.
// FILE: B.java
public class B<T> { public B(T b) { a = b; } public T a; public static <T> B<T> b(B<T> t) { return t; } }
// FILE: b.kt
fun t() { val x: String = B.b(B(null)).a }
