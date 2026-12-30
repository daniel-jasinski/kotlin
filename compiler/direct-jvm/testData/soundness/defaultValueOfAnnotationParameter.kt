// K2: default value of annotation parameter must be a compile-time constant.
annotation class A(val x: Int, val y: Int = x)
