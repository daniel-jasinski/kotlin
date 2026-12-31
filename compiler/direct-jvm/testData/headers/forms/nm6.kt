package forms.nm6
fun f(): Int { val r: String?; try { r = readln() } catch (e: Exception) { return 1 } finally { println() }; return r?.length ?: 2 }
