// K2: 'fun String.unaryPlus(): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
@DslMarker annotation class M
@M interface S { operator fun String.unaryPlus() }
@M class B
fun S.t() { +"a"; with(B()) { +"b" } }
