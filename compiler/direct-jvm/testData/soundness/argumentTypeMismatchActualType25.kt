// K2: argument type mismatch: actual type is 'String', but 'Int' was expected.
interface I { fun m(x: Int): Int = 1 }
interface J { fun m(x: String): Int }
class K : I, J { override fun m(x: String) = super.m("") }
