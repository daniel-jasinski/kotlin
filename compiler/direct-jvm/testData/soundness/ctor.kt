// K2: redeclaration:
annotation class A(val x: Int = 1)
fun f() = ::A
annotation class A
class C(@property:A x: Int)
annotation class A
class C(@param:A x: Int)
