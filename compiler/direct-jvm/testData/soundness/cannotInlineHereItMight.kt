// K2: cannot inline 'tr: (T) -> R?' here: it might contain non-local returns. Add 'crossinline' modifier to parameter declaration 'tr: (T) -> R?'.
class Pr(val n: String, val i: Int?); class Fu(val n: String)
inline fun <T, R> fnn(tr: (T) -> R?, pm: ((T) -> Unit) -> Unit): R? { var r: R? = null; pm { if (r == null) r = tr(it) }; return r }
inline fun <T> fsc(cond: (T) -> Boolean, pm: ((T) -> Unit) -> Unit): T? { var r: T? = null; pm { if (r == null && cond(it)) r = it }; return r }
class Sc { fun pp(n: String, f: (Pr) -> Unit) { f(Pr(n, 3)) }; fun pf(n: String, f: (Fu) -> Unit) { f(Fu(n)) } }
fun chk(s: Sc): String { val sh = fnn(transform@{ p -> if (p.i == null) return@transform null
  val sc = p.i?.let { s } ?: return@transform null
  val inv = fsc(cond = { it.n.isNotEmpty() }, pm = { sc.pf("K", it) })
  inv?.to(p) }, { s.pp("O", it) })
 val (a, b) = sh ?: return "no"; return b.n + a.n }
fun box() = chk(Sc())
