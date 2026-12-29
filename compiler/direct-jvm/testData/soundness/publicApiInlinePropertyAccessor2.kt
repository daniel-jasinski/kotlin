// K2: public-API inline property accessor cannot access non-public-API property accessor.
class C { private var v = 1; inline var x: Int get() = 1; set(n) { v = n } }
