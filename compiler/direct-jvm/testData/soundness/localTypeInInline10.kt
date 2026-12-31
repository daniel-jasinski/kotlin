// K2: the signature of 'fun component1(): <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + { val (a, b) = object { val v = 1 } to 2; b }()
fun box() = "" + f { 1 }
