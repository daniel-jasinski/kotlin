package forms.m9
inline fun <reified T> k(a: () -> T): T = a()
fun h(x: String?) = x ?: k { throw Error() }
