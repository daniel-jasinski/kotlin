// K2: opt-in requirement marker annotation cannot be used on variable.
@RequiresOptIn annotation class M
fun f() { @M val x = 1 }
