// K2: 'fun a(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M class A { @M inner class I { fun g() { a() } }; fun a() {} }
