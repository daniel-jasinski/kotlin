// K2: parameter 'b' is uninitialized here.
val b = ""
class C(val b: String = b)
