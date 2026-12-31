// K2: the signature of 'it: <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let { it.run(); 4 }
fun box() = "" + f { 1 }
