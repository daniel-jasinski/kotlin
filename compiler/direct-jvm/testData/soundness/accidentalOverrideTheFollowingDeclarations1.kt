// K2: accidental override: The following declarations have the same JVM signature (f(Ljava/lang/String;I)I):
abstract class M { abstract fun f(i: String, t: Int): Int }
abstract class A<N : Any> : M() { @JvmName("q") fun N.f(t: Int): Int = 1; fun String.f(t: Int) = 2 }
class R : A<Int>() { override fun f(i: String, t: Int) = 1 }
