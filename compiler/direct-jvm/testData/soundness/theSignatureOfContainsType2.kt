// K2: the signature of 'fun f(x: P): P' contains 'private-in-file' type 'P', but is accessed from 'internal' inline declaration.
private class P
private inline fun f(x: P) = x
internal inline fun g() { f(P()) }
