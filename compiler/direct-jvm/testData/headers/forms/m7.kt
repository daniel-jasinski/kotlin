package forms.m7
inline fun <reified T> k(a: () -> T): T = a()
fun f(): String = k { throw Error() }
fun g(): String? = k { null }
fun h() { val x: Int = k { throw Error() } }
