// K2: member name 'box' is reserved for future releases but is implemented in supertype 'I'.
interface I { fun box() = 1 }
@JvmInline value class A(val x: Int) : I
