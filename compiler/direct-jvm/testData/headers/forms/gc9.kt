package forms.gc9
open class S<T> { class C<T>(val t: T); inner class I(val t: T) }
fun f() = object : S<Int>() { val c = C(""); val d = C("").t.length + I(1).t }
