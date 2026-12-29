// K2: ambiguity between assign operator candidates
class L { operator fun plus(x: Int) = L(); operator fun plusAssign(x: Int) {} }
fun t() { var l = L(); l += 1 }
