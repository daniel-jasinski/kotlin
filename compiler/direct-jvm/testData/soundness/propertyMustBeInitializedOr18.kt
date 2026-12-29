// K2: property must be initialized or be abstract.
class My(y: Int) { val x: Int; init { x = throw Exception() } }
