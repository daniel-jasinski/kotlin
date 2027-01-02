// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun box(): String { var f: String? = null; var r = ""
val c = { f = "a"; val n = f; r += n.length; f.length }; r += c()
return "$r $f" }
