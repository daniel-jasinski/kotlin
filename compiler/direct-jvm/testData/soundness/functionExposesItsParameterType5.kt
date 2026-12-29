// K2: 'protected (in A)' function exposes its 'internal' parameter type 'I'.
open class A { internal class I; protected fun g(p: I) {} }
