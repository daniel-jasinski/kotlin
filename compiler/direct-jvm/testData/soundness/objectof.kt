// K2: inheriting an annotation class is prohibited.
annotation class A(val x: Int = 1)
val o = object : A { }
