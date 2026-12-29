// K2: no value passed for parameter 'p2'.
fun a(f: context(Int) String.() -> Int) = context(1, "") { f() }
