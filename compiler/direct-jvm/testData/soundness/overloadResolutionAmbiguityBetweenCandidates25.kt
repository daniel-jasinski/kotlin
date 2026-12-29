// K2: overload resolution ambiguity between candidates
fun f(d: String) { if (d == null) { println(d) } else { d.length } }
