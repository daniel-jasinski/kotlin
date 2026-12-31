package forms.jsonH
abstract class M { fun String.f(t: Int) = 2 }
abstract class A<N : Any> : M() { @JvmName("q") fun N.f(t: Int): Int = 1 }
class R : A<String>()
