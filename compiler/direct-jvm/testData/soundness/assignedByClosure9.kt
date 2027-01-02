// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun run2(b: () -> Unit) = b()
fun box(): String { var f: String? = null; var r = ""
fun c(e: String) { f = e; run2 { f = null }; f = e;  r += f.length }; c("a")
return "$r $f" }
