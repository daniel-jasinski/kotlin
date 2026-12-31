package forms.nn15
fun f(b: Boolean): Int { val r: Int; try { r = 1; if (b) throw Exception() } catch (e: Exception) { return 2 } finally { println() }; return r }
