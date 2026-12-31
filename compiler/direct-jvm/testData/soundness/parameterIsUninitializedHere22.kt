// K2: parameter 'a' is uninitialized here.
class I { operator fun invoke() = 1 }
fun a() = 1
fun f(b: Int = a(), a: I = I()) = b
