// K2: default value of annotation parameter must be a compile-time constant.
fun g() = 1
annotation class A(val x: Int = g())
