// K2: 'Nothing' property type cannot be specified with type alias.
typealias N = Nothing
val f: N get() = throw Exception()
