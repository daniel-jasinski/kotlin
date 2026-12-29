// K2: callable reference to 'private-in-class' declaration 'p' inside 'internal' inline declaration.
class C { private fun p() = 1; internal inline fun t(): Any = this::p }
