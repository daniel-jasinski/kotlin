// K2: conflicting overloads
fun <T : CharSequence> q(x: T) {}
fun <R> q(x: CharSequence) {}
