package forms.nm12
fun f(): Int { var r: String?; try { r = readln(); println(r) } catch (e: Exception) { r = "x" } ; return r?.length ?: 2 }
