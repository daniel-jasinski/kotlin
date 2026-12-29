// K2: property initializers are prohibited for properties with explicit backing field declaration.
class C { val x: List<Int> = listOf(1) 
 field = mutableListOf(1) }
