// K2: unresolved reference 'length' on receiver of type 'Any?'.
open class A<T> { fun f() { if (this is C) { (this as B).z().length } } }
open class C : A<String>()
class B<T> : A<T>() { fun z(): T = TODO() }
