// K2: smart cast to 'String' is impossible, because 'f' is a local variable that is mutated in a capturing closure.
fun run2(b: () -> Unit) = b()
fun box(): String { var f: String? = null; var r = ""
run2 { if (f == null) f = "e" else r += f.length }; run2 { if (f == null) f = "e" else r += f.length }
return "$r $f" }
