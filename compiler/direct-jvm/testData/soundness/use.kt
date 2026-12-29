// K2: redeclaration:
annotation class A
@field:A val x: Int = 1
annotation class A
@field:A val x: Int get() = 1
