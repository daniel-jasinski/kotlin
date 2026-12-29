// K2: property must be initialized or be abstract.
class C { val e: List<Int>; val m: String?
  init { listOf(1).forEach { e = listOf(it); m = "OK" } } }
