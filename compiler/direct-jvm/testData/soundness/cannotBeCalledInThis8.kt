// K2: 'fun x(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { fun t() { B().apply { x() } }; fun x() {} }
@M class B { fun y() {} }
