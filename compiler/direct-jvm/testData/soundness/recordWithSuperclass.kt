// K2: record cannot extend a class.
open class B
@JvmRecord data class A(val a: Int) : B()
