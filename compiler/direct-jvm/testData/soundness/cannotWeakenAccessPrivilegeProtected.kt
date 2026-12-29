// K2: cannot weaken access privilege protected for 'f' in 'A'.
open class A { public open fun f() {} }
class B : A() { protected override fun f() {} }
