// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun box(): String { var f: String? = null; var r = ""
fun c() { if (r == "") { f = "q"; r = "1"; return }; when (val n = f) { null -> {}; else -> r += f.length } }; c(); c()
return "$r $f" }
