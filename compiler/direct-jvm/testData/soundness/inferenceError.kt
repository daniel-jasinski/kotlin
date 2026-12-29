// K2: inference error.
fun contract(f: () -> String): String = f()
var r = ""
fun g() { contract { r = "OK"; "" } }
fun box(): String { g(); return r }
