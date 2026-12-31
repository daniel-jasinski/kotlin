package forms.ni12
open class A { open fun x() = 1 }
inline fun f(): A = object : A() { override fun x() = super.x() + 1 }
fun g() = f().x()
