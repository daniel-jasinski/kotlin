// K2: return type mismatch: expected 'Int', actual 'String?'.
val <T> T.bar : T
    get() = this
fun f(): Int = String?::bar.get("")
