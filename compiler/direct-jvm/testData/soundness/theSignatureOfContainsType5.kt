// K2: the signature of 'constructor(): P' contains 'private-in-file' type 'P', but is accessed from 'internal' inline declaration.
private class P { fun x() = 1 }
internal inline fun f() { P() }
