// K2: property must be initialized or be abstract.
class RF(val s: String) { fun len() = s.length; inline fun <R> use(f: (RF) -> R): R = f(this) }
class C { val e: List<Int>; val m: String?
  init { RF("x").use { r -> e = listOf(r.len()); m = "OK" } } }
fun box() = C().m!!
