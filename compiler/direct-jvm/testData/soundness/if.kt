// K2: control flow in annotation argument is not supported.
annotation class A(val b: Int)
@A(if (true) 1 else 2) fun f() {}
