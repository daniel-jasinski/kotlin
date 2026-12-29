// K2: redeclaration:
annotation class A
@A @A fun f() {}
annotation class A
@get:A val x: Int @A get() = 1
