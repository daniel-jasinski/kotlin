// K2: inherited platform declarations clash: The following declarations have the same JVM signature (getX()I)
interface A { fun getX(): Int }
interface C { val x: Int }
abstract class B : A, C
