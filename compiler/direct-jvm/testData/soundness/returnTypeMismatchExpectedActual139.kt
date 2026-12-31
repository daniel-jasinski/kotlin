// K2: return type mismatch: expected 'Int', actual 'C<T (of fun <T> f)>'.
class C<T>(val t: T?)
fun <T> f(x: T?): Int = C(x)
