// K2: 'Nothing' return type cannot be specified with type alias.
typealias N = Nothing
fun g() { fun f(): N = throw Exception() }
