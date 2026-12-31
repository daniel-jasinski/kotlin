// K2: the signature of 'it: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): () -> Int { g(); return object : () -> Int { override fun invoke() = object { val v = 1 }.let { it.v } } }
fun box() = "" + f { 3 }()
