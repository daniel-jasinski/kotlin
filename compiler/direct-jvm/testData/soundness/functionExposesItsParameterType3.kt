// K2: 'internal' function exposes its 'protected (in A)' parameter type 'P'.
open class A { protected class P; internal fun f(p: P) {} }
