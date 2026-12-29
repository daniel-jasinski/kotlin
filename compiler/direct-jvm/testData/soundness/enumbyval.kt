// K2: enum annotation argument must be an enum constant.
enum class E { X }
annotation class A(val e: E)
val v = E.X
@A(v) fun f() {}
