// K2: return type mismatch: expected 'String', actual 'Unit'.
fun t() { val r: () -> String = { for (i in TODO() as List<Int>) {} } }
