package forms.js9
interface I { fun <T : List<Int>> T.a(): Int }
abstract class A : I { @JvmName("q") fun List<Int>.a(): Int = 1 }
