// K2: 'Nothing' return type cannot be specified with type alias.
typealias MyNothing = Nothing
fun f(): MyNothing = throw Exception()
