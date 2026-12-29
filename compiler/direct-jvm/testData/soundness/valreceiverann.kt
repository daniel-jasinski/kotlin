// K2: annotation argument must be a compile-time constant.
annotation class A(val x: Int)
object O { const val K = 1 }
val v = O
@A(v.K) fun f() {}
