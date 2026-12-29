// K2: properties with explicit backing fields cannot have accessors.
class C { val x: List<Int> field = mutableListOf(1)
  get() = field }
