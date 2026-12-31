package forms.op8
annotation class A(@get:JvmName("k") val kind: Int = 1, val x: Int = 2)
@A(1, 2) fun f(@A(x = 4) y: Int) {}
