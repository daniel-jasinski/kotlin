// K2: initializer type mismatch: expected 'Invariant<Any?>', actual 'Invariant<String!>!'.
// FILE: Invariant.java
public class Invariant<T> {}
// FILE: Generic.java
public class Generic<T> { public Invariant<String> getInvariant() { return new Invariant<>(); } }
// FILE: Box.java
public class Box<T extends Generic> { public T raw = (T) new Generic(); }
// FILE: a.kt
fun g(b: Box<*>) { val r = b.raw; val i: Invariant<Any?> = r.getInvariant() }
fun box() = "OK"
