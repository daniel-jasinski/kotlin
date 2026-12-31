// K2: accidental override: The following declarations have the same JVM signature (a(Ljava/lang/Object;)I):
interface I { fun <T : Any> T.a(): Int }
abstract class A : I { fun Any.a(): Int = 1 }
