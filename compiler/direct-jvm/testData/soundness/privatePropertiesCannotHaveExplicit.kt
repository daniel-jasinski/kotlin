// K2: private properties cannot have explicit backing fields.
class C { private val x: List<Int> field = mutableListOf(1); fun f() = x.add(1) }
