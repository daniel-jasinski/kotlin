package forms.gb6
interface A<T>
fun <T> A<T>.f(): T? = if (this is B) this.z() else null
class B<T> : A<T> { fun z(): T = TODO() }
