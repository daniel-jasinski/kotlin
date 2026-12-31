// K2: accidental override: The following declarations have the same JVM signature (getClass()Ljava/lang/Class;):
class A { fun getClass(): Class<*> = A::class.java }
