// K2: parameter 'b' is uninitialized here.
val b = ""
enum class C(val a: String = b, val b: String = "") { X }
