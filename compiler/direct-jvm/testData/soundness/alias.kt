// K2: redeclaration:
annotation class A
@A typealias T = Int
annotation class A
typealias T = A
@T fun f() {}
