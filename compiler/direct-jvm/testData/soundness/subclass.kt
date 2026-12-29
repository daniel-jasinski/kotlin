// K2: inheriting an annotation class is prohibited.
annotation class A(val x: Int = 1)
class B : A(1)
