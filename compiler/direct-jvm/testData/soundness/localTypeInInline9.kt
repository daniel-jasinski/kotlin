// K2: the signature of 'fun get(index: Int): <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 })[0].v
fun box() = "" + f { 1 }
