package forms.gh12
import java.util.concurrent.*
fun n(): Int? = 1
fun f(m: ConcurrentHashMap<String, Int>) { val x = m.getOrPut("") { n() }; x.toString(); if (x == null) return }
