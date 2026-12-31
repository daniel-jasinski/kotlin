package forms.mc1
class MC<I : Any, O>(g: (I) -> O, private val s: (O, I) -> I, private val t: (MC<I, *>) -> String)
class Ok(val c: String?) { fun copy(c: String?) = this }
class TB<OUT : Any>(val get: (String) -> (Ok) -> List<OUT>, private val ts: MC<Ok, *>.() -> String) {
  fun a(d: Boolean) = MC({ get("")(it).first() }, { v, t -> when (d) { true -> t.copy(c = v.toString()); else -> t.copy(c = null) } }, { ts(it) })
}
