// K2: property must be initialized or be abstract.
class A { val x: Int; constructor(a: Any) { x = 1 }; constructor(a: Any, b: Int) : this(a) { throw Exception() } }
