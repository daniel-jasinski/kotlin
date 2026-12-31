package forms.nm7
fun f(): Int { val r: String?; try { r = readln() } catch (e: Exception) { println(); return 1 }; return r?.length ?: 2 }
