// K2: 'internal' subclass exposes its 'protected (in A)' supertype 'B'.
open class A { protected open class B }
open class C : A() { open class D { internal open class E : A.B() } }
