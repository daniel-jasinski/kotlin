package forms.pr3
class F(val message: String, var n: Int, val o: Int?) { override fun toString() = message }
fun c(): Boolean { val l = listOf(F("b", 2, 1), F("a", 2, 1), F("c", 1, 1))
 return l.stream().map(F::message).toList() != listOf("b", "a", "c") || l.stream().mapToInt(F::n).sum() != 5 }
