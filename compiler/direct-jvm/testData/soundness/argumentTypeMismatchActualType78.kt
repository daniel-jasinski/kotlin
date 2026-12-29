// K2: argument type mismatch: actual type is 'Int', but 'String?' was expected.
var <T> T.bar : T
    get() = this
    set(value) { }
fun f() { String?::bar.set(null, 1) }
