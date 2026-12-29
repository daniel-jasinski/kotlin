// K2: cannot infer type for type parameter 'D'. Specify it explicitly.
fun f(x: List<Map<String, Collection<Int>>>) = W(x)
class W<D>(val u: List<Map<D, Collection<D>>>)
sealed class Inc<out D>(val s: String?) { sealed class We<out D>(s: String?) : Inc<D>(s) { class CS<D>(val un: List<Pair<D, Map<Inc<D>, Collection<D>>>>) : We<D>("") } 
  sealed class St<out D> : Inc<D>("z") }
fun g(l: List<Pair<String, Map<Inc.We<String>, MutableCollection<String>>>>): Inc<String> = Inc.We.CS(l)
fun <T> h(l: ArrayList<Pair<T, Map<Inc.We<T>, MutableCollection<T>>>>): Inc.We<T>? { return Inc.We.CS(l) }
