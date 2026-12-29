// K2: 'lateinit' modifier is not allowed on local variables of inline class types.
@JvmInline value class V(val s: String)
fun f() { lateinit var x: V }
