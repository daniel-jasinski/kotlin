// K2: the signature of 'it: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + object { val v = 1; val w = object { val z = 2 } .let { it.z } }.w
fun box() = "" + f { 1 }
