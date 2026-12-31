package forms.nn21
fun f(b: Boolean): Int { val r: String?; try { r = readlnOrNull(); if (r == null) return 1 } finally { println() }; return r.length }
