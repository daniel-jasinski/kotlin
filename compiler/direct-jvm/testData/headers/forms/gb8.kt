package forms.gb8
interface A<T> { fun f(): T? = with("") { if (this@A is B) z() else null } }
class B<T> : A<T> { fun z(): T = TODO() }
