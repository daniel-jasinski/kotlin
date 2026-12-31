// K2: overload resolution ambiguity between candidates:
fun h(a: java.util.concurrent.Callable<String>) = 1
fun h(a: java.util.function.Supplier<String?>) = ""
fun f() = h { "" }
