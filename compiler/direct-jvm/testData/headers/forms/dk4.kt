package forms.dk4
class F(val message: String, val n: Int)
fun f(s: java.util.stream.Stream<F>) = s.map(F::message)
fun g(s: java.util.stream.Stream<F>) = s.mapToInt(F::n)
fun h(s: java.util.Optional<F>) = s.map(F::message).orElse("")
fun i(s: MutableList<F>) = s.sortWith(java.util.Comparator.comparing(F::message))
