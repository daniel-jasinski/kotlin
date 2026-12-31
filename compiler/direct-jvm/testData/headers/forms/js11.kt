package forms.js11
interface I { fun <T : Any> T.a(): Int }
abstract class A { @JvmName("q") fun Any.a(): Int = 1 }
abstract class B : A(), I
