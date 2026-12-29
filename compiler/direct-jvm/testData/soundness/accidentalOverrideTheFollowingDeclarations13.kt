// K2: accidental override: The following declarations have the same JVM signature (getX()I)
open class A { fun getX() = 1 }
class B : A() { val x = 1 }
