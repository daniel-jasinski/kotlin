// K2: 'val' cannot be reassigned.
fun t() = true
fun f(m: MutableList<() -> Unit>) { m += ::t }
