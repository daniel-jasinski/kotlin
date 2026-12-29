// K2: multiple supertypes available. Specify the intended supertype in angle brackets, e.g. 'super<Foo>'.
interface I { fun m(): Int = 1 }
interface J { fun m(): Int = 2 }
class K : I, J { override fun m() = super.m() }
