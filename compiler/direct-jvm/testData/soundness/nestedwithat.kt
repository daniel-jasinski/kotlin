// K2: annotations cannot be used as annotation arguments.
annotation class B
annotation class A(val b: B)
@A(@B) fun f() {}
