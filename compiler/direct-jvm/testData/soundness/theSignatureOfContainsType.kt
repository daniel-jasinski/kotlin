// K2: the signature of 'fun mk(): P' contains 'private-in-file' type 'P', but is accessed from 'internal' inline declaration.
private class P { fun f() = 1 }
private fun mk() = P()
internal inline fun t() = mk().f()
