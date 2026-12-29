// K2: no context argument for 'a: C' found.
class C { inner class D { fun g() = f() }; class E { fun g() = f() } }
context(a: C) fun f(): Int = 1
