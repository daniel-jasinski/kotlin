// K2: property delegate must have a 'setValue(Nothing?, KMutableProperty0<Int>, Int)' method. None of the following functions is applicable
class D(val v: Int) { operator fun getValue(t: Any?, p: Any?) = v; operator fun setValue(t: Any?, p: Any?, v: String) {} }
fun f() { var x by D(1) }
