package forms.u3
fun <T> k(c: Class<T>, d: T): T = d
fun f() = k(String::class.java, null)
fun g() = k(String::class.java, "")
fun h(s: String?) = k(String::class.java, s)
