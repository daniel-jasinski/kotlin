// K2: named context parameters in function types are unsupported. Use syntax 'context(Type)' instead.
fun a(f: context(x: Int) () -> Int) = 1
