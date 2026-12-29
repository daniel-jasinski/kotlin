// K2: redeclaration:
annotation class A(val x: Int = 1)
val o = object : A { }
annotation class A
@A object O
