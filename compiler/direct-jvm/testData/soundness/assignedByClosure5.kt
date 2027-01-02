// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
f = "a"; fun c(e: String) { r += f.length; f = e };  c("a")
return "$r $f" }
