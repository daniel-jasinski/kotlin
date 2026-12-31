package forms.u4
fun <T> k(c: Class<out T>, d: T): T = d
fun f() = k(String::class.java, null)
fun h(s: String?) = k(String::class.java, 1)
