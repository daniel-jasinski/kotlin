// K2: variable 'x' must be initialized.
class C { var m: Int? = 1 }
fun f(c: C?) { val x: Int; c?.m = 5.also { x = 1 }; println(x) }
