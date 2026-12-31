// K2: the signature of 'it: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.also { it.v }.v
fun box() = "" + f { 1 }
