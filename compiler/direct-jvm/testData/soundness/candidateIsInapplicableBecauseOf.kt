// K2: candidate 'fun suspend () -> Unit.x(): Unit' is inapplicable because of a receiver type mismatch. Actual receiver type is '() -> Unit'.
fun (suspend () -> Unit).x() {}
fun f(g: () -> Unit) { g.x() }
