// K2: properties with explicit backing fields must be final.
open class C { open val x: List<Int> field = mutableListOf(1) }
