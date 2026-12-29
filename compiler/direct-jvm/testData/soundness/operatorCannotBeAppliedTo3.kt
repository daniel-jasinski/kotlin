// K2: operator '!=' cannot be applied to 'Long' and 'Int'.
fun foo(): Long = 1
fun f() = if (foo() != 1) "F" else "OK"
