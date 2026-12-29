// K2: 'internal' subclass exposes its 'protected (in A)' supertype 'P'.
open class A { protected open class P; internal class Q : P() }
