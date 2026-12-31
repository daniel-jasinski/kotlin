package forms.gb7
interface A<T> { fun f(): T? = with(this) { if (this is B) this.z() else null } }
class B<T> : A<T> { fun z(): T = TODO() }
