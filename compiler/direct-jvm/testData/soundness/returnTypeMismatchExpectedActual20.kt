// K2: return type mismatch: expected 'Int?', actual 'List<String>?'.
fun f(x: List<Any>?): Int? = x?.map { "" }
