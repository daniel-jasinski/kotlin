// K2: default value of annotation parameter must be a compile-time constant.
annotation class A(val y: Int = 1, val z: Int = y)
