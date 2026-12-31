// K2: expression in class literal has nullable type 'String?'. Use '!!' to make the type non-nullable.
fun f(l: List<Int?>) = l.map(Any?::toString).joinToString()
fun g(l: List<Int?>) = l.map(Int?::toString)
fun h(l: List<String?>) = l.map { it::class }
