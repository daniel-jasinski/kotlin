// K2: platform declaration clash: The following declarations have the same JVM signature (xLjava/lang/String;)
class A { lateinit var x: String
 companion object { const val x = "c" } }
