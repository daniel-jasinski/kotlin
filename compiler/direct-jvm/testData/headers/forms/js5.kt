package forms.js5
interface I { fun <T : List<Int>> T.a(): Int }
abstract class A : I { fun Any.a(): Int = 1 }
