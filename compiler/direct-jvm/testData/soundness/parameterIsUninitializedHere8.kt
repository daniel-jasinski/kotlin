// K2: parameter 'b' is uninitialized here.
val b = ""
class C(val a: String = b, val b: String = "")
