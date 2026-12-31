// K2: the signature of 'it: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal class C { inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { it.v } }
fun box() = "" + C().f { 3 }
