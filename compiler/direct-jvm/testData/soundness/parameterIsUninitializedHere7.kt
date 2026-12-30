// K2: parameter 'b' is uninitialized here.
val b = ""
class C(a: String = b, b: String = "")
