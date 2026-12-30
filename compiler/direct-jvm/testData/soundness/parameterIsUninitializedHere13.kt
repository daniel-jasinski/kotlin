// K2: parameter 'b' is uninitialized here.
val b = ""
data class C(val a: String = b, val b: String = "")
