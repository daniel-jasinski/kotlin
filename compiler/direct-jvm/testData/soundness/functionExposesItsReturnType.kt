// K2: 'public' function exposes its 'protected (in A)' return type 'I'.
class A { protected class I(val r: Int) }
fun f() = A.I(1)
