// K2: parameter 'b' is uninitialized here.
val b = ""
annotation class C(val b: String = "")
class D { constructor(a: String = b, b: String = "") }
