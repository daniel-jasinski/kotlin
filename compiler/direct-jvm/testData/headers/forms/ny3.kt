package forms.ny3
fun f(l: List<Int>): Int { var r = 0; a@ for (i in l) { for (j in l) { l.run { l.let { if (j > 1) continue@a; r += j; if (i > 3) break@a } } } }; return r }
