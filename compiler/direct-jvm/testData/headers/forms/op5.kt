package forms.op5
annotation class A(@get:JvmName("k") val kind: Int = 1, @get:JvmName("s2") val s: Array<String> = ["x"])
@A(kind = 3) class C
fun f(c: C) = (c.javaClass.annotations[0] as A).kind
fun g() = A()
