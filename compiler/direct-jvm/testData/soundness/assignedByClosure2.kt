// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
fun c(e: String) { if (f == null) f = e else r += f.length }; fun d() { f = null }; c("a"); d(); c("b")
return "$r $f" }
