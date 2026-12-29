// K2: WARNING
@RequiresOptIn("WARNING") annotation class M
@M fun g() = 1
fun f() = g()
