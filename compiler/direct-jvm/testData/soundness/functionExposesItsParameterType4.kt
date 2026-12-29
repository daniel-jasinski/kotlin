// K2: 'internal & protected (in Q)' function exposes its 'protected (in A)' parameter type 'P'.
open class A { protected open class P; internal class Q { protected fun g(p: P) {} } }
