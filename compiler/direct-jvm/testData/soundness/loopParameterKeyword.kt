// K2: 'val' on loop parameter is prohibited.
fun box(): String { var s = ""; for (val i in 1..4) { s += i }; return s }
