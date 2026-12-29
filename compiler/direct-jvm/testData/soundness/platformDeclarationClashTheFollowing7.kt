// K2: platform declaration clash: The following declarations have the same JVM signature (xLjava/lang/String;)
class A { @JvmField val x = "x"
 companion object { @JvmField val x = "c" } }
