// K2: the signature of 'fun mk(): A.B' contains 'private-in-class' type 'A.B', but is accessed from 'internal' inline declaration.
class A { private class B { fun q() = 1 }; private fun mk() = B(); internal inline fun t() = mk().q() }
