// K2: 'val' cannot be reassigned.
class C { val v = 1 }
fun f(c: C?) { c?.v++ }
