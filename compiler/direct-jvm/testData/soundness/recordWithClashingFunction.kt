// K2: platform declaration clash: The following declarations have the same JVM signature (a()I):
@JvmRecord data class A(val a: Int) { fun a() = 1 }
