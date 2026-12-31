package forms.ny10
fun f(s: String?): Int { while (true) { val x = s ?: run { break }; if (x.length > 1) continue }; return s!!.length }
