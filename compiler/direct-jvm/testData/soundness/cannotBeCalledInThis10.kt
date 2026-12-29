// K2: 'context(a: A) fun u(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A
@M class B
context(a: A) fun u() {}
context(a: A) fun B.t() { with(B()) { u() } }
