package sample.rejected
fun <T> build(f: (List<T>) -> T): T = error("unused")
fun <T> invalid() = build { it.first() }
