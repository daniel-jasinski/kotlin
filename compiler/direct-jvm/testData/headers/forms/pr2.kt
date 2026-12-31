package forms.pr2
class F(val message: String, var n: Int)
fun c(l: List<F>) = l.sortedWith(java.util.Comparator.comparing(F::n).thenComparing(F::message)).toString() != "[c, a, b]"
