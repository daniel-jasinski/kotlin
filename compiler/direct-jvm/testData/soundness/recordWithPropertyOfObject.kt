// K2: platform declaration clash: The following declarations have the same JVM signature (hashCode()I):
@JvmRecord data class A(val hashCode: Int, val notify: Int)
