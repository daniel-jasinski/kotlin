// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun box(): String { var f: String? = null; var r = ""
fun c() { f = "x" }; f = "a"; val n = f; r += n.length; c()
return "$r $f" }
