// K2: initializer type mismatch: expected 'B<String>', actual 'B<String?>!'.
// FILE: B.java
public class B<T> { public B(T t) {}  public T g() { return null; } static <T> B<T> of(T t) { return new B<T>(t); } }
// FILE: a.kt
fun f(s: String?) { val z = B.of(s); val c: B<String> = z; }
