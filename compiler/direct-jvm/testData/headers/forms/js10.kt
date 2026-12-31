package forms.js10
interface I { fun <T : Any> T.a(): Int }
abstract class A : I { @JvmName("q") fun Any.a(): Int = 1 }
