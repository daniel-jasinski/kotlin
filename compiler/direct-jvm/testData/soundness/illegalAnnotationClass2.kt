// K2: illegal annotation class 'Suppress'.
class B { open class P { class Suppress } }
class C : B.P() { @Suppress("x") fun f() = 1 }
