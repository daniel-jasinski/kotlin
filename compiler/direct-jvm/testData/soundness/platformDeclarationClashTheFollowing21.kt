// K2: platform declaration clash: The following declarations have the same JVM signature (getA()I):
@file:JvmMultifileClass
@file:JvmName("F")
val a = 1
fun getA() = 2
