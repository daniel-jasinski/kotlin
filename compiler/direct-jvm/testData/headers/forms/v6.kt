package forms.v6
class C<T>(val c: Class<T>, val t: T)
fun f(x: String?)= C(String::class.java, x)
