// K2: 'lateinit' modifier is not allowed on delegated properties.
fun f() { lateinit var x: String by lazy { "" } }
