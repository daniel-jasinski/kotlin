// K2: the signature of 'fun get(): <anonymous>!' contains 'local' type '<anonymous>!', but is accessed from 'internal' inline declaration. the signature of 'fun get()
internal inline fun f(g: () -> Int): Int = g() + { val s = java.util.concurrent.atomic.AtomicReference(object { val v = 1 }); s.get().v }()
fun box() = "" + f { 1 }
