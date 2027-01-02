// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
fun c(e: String) { while (r.length < 3) { if (f != null) r += f.length; f = e; r += f.length } }; c("a")
return "$r $f" }
