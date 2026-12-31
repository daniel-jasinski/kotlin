package forms.on1
annotation class A(@get:JvmName("k") val kind: Int = 1, val s: String = "x")
fun f() = A(2)
fun main() = println(f())
