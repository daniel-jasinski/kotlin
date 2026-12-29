// K2: properties with explicit backing fields cannot have accessors.
class C { val a: Any
 field = 1
 get() = 2 }
