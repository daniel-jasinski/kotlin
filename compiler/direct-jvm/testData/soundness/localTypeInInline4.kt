// K2: the signature of 'fun iterator(): Iterator<<anonymous>>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration. the signature 
internal inline fun f(g: () -> Int): Int = g() + { for (x in listOf(object { val v = 1 })) { x.v } ; 1 }()
fun box() = "" + f { 1 }
