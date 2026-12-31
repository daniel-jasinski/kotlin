package forms.ny1
fun f(l: List<Int>) { for (i in l) { l.forEach { if (it > 1) continue; if (it > 5) break } } }
