// K2: expression is treated as a trailing lambda argument; consider separating it from the call with semicolon.
fun f() = 1
fun g() { val x = f()
 { 1 } }
