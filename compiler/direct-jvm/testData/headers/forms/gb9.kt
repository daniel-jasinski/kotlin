package forms.gb9
open class A<T : Any> { fun f() = when (this) { is B -> z(); else -> null } }
class B<T : Any> : A<T>() { fun z(): T? = null }
