// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
fun c(e: String) { f = e; r += f.length; val g = f; fun d() { f = "x" }; d(); if (f != null) r += f.length };  c("a")
return "$r $f" }
