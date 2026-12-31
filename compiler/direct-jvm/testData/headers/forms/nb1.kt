package forms.nb1
class P(val a: Int)
fun r(x: StringBuilder): P { x.apply { val id = length; return when (id) { 1 -> P(1); 2 -> P(2); else -> throw Exception() } } }
