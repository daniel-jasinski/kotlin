// K2: extension or contextual function type is not allowed as a supertype.
class C : String.() -> Unit { override fun invoke(p: String) {} }
