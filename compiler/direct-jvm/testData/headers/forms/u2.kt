package forms.u2
fun <T> k(c: Class<T>?): T = TODO()
fun f(x: Any?) = k(x?.let { it::class.java })
fun g(): String = k(String::class.java)
fun h(): String? = k(String::class.java)
fun i() = k(String::class.java)
fun j() = k(Int::class.java)
