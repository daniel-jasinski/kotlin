// K2: Java type mismatch: expected '(Mutable)List<String?>!' but found 'MutableList<String>'. Use explicit cast.
// FILE: B.java
public class B<T> { public B(T t) {}  public T g() { return null; } static <T> B<T> of(T t, java.util.List<T> u) { return new B<T>(t); } }
// FILE: a.kt
fun f(s: String?, l: List<String>, k: MutableList<String>, m: MutableList<String?>) { val z: B<String> = B.of(s, l); val z2 = B.of(s, k);  val z3: Int = B.of("a", k); val z4: Int = B.of(s, l) }
