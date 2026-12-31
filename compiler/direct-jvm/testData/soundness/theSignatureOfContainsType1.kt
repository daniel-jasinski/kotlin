// K2: the signature of 'constructor(x: Int): P' contains 'private-in-file' type 'P', but is accessed from 'internal
private class P(val x: Int)
internal inline fun b() = P(1).x
