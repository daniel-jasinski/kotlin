// K2: this type parameter violates the Non-Expansive Inheritance Restriction.
// FILE: D.java
public interface D<W> {}
// FILE: C.java
public interface C<X> extends D<P<X, X>> {}
// FILE: a.kt
interface P<A, B> : D<C<D<B>>>
