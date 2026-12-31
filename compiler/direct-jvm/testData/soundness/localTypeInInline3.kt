// K2: the signature of 'it: List<<anonymous>>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).let { it.size }
fun box() = "" + f { 1 }
