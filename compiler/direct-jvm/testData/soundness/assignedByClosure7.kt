// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
fun c(b: () -> String) { b().let { x -> if (f == null) f = x else r += f.length } }; c { "a" }; c { "b" }; f = null
return "$r $f" }
