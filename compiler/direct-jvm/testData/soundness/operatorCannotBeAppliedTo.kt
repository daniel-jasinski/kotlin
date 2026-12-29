// K2: operator '==' cannot be applied to 'Nothing?' and 'Int'.
fun f(x: String?): Boolean { if (x == null) { return x == 3 }; return false }
fun box() = if (f(null)) "no" else "OK"
