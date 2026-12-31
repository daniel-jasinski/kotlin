// K2: variable 'r' must be initialized.
fun f(): Int { val r: String?; try { r = readln(); println(r) } catch (e: Exception) { throw e } finally { println(r) }; return r?.length ?: 2 }
