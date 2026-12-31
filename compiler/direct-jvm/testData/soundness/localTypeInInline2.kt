// K2: the signature of 'x: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { x -> x.v }
fun box() = "" + f { 1 }
