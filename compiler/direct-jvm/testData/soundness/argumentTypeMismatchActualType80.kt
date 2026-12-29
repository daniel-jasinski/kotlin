// K2: argument type mismatch: actual type is 'Int', but 'String?' was expected.
var <T> T.bar : T
    get() = this
    set(value) { }
fun f() { val r = String?::bar; r.set(null, 1) }
