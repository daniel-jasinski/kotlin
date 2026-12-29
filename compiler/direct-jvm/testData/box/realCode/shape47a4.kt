// FILE: B.java
public class B<T> { public B(T t) {}  public T g() { return null; } static <T> B<T> of(T t) { return new B<T>(t); } }
// FILE: a.kt
fun f(s: String?) { val c: B<String> = B.of(s) }
// FILE: box.kt
fun box() = "OK"
