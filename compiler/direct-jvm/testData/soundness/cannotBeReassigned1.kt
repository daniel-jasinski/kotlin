// K2: 'val' cannot be reassigned.
fun f(): Int { val r: String?; try { r = readln() } catch (e: Exception) { r = null }; return r?.length ?: 2 }
