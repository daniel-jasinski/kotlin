// K2: platform declaration clash: The following declarations have the same JVM signature (k()I):
annotation class A(@get:JvmName("k") val kind: Int = 1, val k: Int = 2)
