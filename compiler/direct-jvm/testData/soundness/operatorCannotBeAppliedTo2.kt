// K2: operator '==' cannot be applied to 'Nothing?' and 'Boolean'.
fun f(x: Int?, y: Boolean): Boolean { if (x == null) return x == y; return false }
