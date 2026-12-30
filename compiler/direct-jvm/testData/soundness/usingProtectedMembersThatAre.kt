// K2: using protected members that are not '@JvmStatic' in the superclass companion is not yet supported.
open class A { companion object { @get:JvmStatic protected val foo = 1 } }
class C : A() { fun t() = foo }
