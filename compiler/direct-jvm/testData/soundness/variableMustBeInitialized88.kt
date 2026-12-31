// K2: variable 'r' must be initialized.
fun f(): Int { val r: String?; try { r = readln() } catch (e: Exception) { println() }; return r?.length ?: 2 }
