// K2: using protected members that are not '@JvmStatic' in the superclass companion is not yet supported.
package p
import p.A.Companion.k
open class A { fun g() = k(); companion object { protected fun k() = 2 } }
class B : A() { fun h() = k() }
