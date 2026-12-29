// K2: type 'D' has no method 'setValue(Nothing?, KMutableProperty0<*>, Int)', so it cannot serve as a delegate for var (read-write property).
class D(val v: Int) { operator fun getValue(t: Any?, p: Any?) = v }
fun f() { var x by D(1); x = 1 }
