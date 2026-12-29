// FILE: B.java
public class B<T> { public B(T t) {}  public T g() { return null; } static <T> B<T> of(T t) { return new B<T>(t); } }
// FILE: a.kt
fun g(s: B<String>) {}
fun f(s: String?) { g(B(s)); g(B.of(s)); g(B.of(null)) }
// FILE: box.kt
fun box() = "OK"
