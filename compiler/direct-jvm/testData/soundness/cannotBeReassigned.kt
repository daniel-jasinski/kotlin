// K2: 'val' cannot be reassigned.
class C { val x: C? = null; private var n = 0; var m = 1; private set; lateinit var l: String }
fun f(c: C?) { c?.x = C() }
