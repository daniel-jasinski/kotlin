// K2: accidental override: The following declarations have the same JVM signature (a(Ljava/lang/Object;)I):
interface I { fun <T> a(x: T): Int }
abstract class A : I { fun a(x: Any?): Int = 1 }
