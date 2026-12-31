// K2: return type mismatch: expected 'Int', actual 'C<String?>'.
class C<T>(val c: Class<T>, val t: T)
fun f(x: String?): Int = C(String::class.java, x)
