package forms.ni13
open class A { open fun x() = 1 }
class B : A() { internal inline fun y() = super.x() }
