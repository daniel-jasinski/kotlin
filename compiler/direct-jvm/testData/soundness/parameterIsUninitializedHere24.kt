// K2: parameter 'a' is uninitialized here.
class C(val b: Int = a(), val a: () -> Int = { 1 })
fun a() = 1
