// K2: accidental override: The following declarations have the same JVM signature (a(Ljava/util/List;)I):
interface I { fun <T : List<Int>> T.a(): Int }
abstract class A : I { fun List<String>.a(): Int = 1 }
