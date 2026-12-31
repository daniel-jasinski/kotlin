package forms.jsonE
abstract class M { abstract fun f(i: String, t: Int): Int }
abstract class A<N : Any> : M() { abstract fun f(j: N, t: Int): Int }
class R : A<String>() { override fun f(i: String, t: Int) = 1 }
