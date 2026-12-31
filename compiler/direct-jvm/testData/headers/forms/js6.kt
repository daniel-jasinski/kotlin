package forms.js6
interface I { fun <T : List<Int>> T.a(): Int }
abstract class A : I { fun Any.a(): Int = 1 }
class B : A() { override fun <T : List<Int>> T.a(): Int = 2; fun f() = listOf(1).a() + "".a() }
