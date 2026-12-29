// K2: public-API inline function cannot access non-public-API property accessor.
class A { var x: String = ""
  internal set
 inline fun i(a: String) { x += a } }
