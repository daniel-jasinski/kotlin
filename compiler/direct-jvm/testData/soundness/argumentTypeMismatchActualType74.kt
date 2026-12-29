// K2: argument type mismatch: actual type is 'Nothing?', but 'String' was expected.
// FILE: B.java
public class B<T> { public B(T b) { a = b; } public T a; public static <T> B<T> of(T t) { return null; } public static <T> B<T> b(B<T> t) { return t; } }
// FILE: b.kt
fun s(x: String) {}
fun t() { s(B.of(null).a) }
