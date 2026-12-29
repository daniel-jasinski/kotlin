// K2: initializer type mismatch: expected 'Int', actual 'B<String?>!'.
// FILE: B.java
public class B<T> { public B(T t) {}  public T g() { return null; } static <T> B<T> of(T t, T u) { return new B<T>(t); } }
// FILE: a.kt
fun f(s: String?) { val z: Int = B.of(s, "a"); val y: Int = B.of("a", "b") }
