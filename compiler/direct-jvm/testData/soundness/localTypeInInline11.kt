// K2: the signature of 'fun invoke(): <anonymous>' contains 'local' type '<anonymous>', but is accessed from 'internal' inline declaration.
internal inline fun f(g: () -> Int): Int = g() + { val h = { object { val v = 1 } }; h().v }()
fun box() = "" + f { 1 }
