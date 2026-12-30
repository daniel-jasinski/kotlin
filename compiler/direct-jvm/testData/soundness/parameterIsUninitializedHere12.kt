// K2: parameter 'b' is uninitialized here.
fun b() = ""
fun foo(a: String = b(), b: () -> String = { "" }) {}
