// K2: inherited platform declarations clash: The following declarations have the same JVM signature (a(Ljava/util/L
interface I { fun <T : List<Int>> T.a(): Int }
abstract class A { fun List<String>.a(): Int = 1 }
abstract class B : A(), I
