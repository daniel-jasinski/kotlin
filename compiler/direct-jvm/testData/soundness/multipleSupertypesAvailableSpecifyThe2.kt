// K2: multiple supertypes available. Specify the intended supertype in angle brackets, e.g. 'super<Foo>'.
interface I { val m: Int }
interface J { val m: Int }
class K : I, J { override val m get() = super.m }
