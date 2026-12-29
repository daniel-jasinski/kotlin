// K2: multiple supertypes available. Specify the intended supertype in angle brackets, e.g. 'super<Foo>'.
interface I { fun m(x: Int): Int = 1 }
interface J { fun m(x: String): Int = 2 }
class K : I, J { fun m() = super.m(1) }
