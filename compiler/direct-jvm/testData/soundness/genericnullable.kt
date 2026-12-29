// K2: 'lateinit' modifier is not allowed on properties of a type with nullable upper bound.
fun <T> f() { lateinit var x: T }
