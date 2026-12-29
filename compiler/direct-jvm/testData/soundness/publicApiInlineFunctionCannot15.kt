// K2: public-API inline function cannot access non-public-API property accessor.
class A { var x: Int = 1
  private set
 inline fun i() { x++ } }
