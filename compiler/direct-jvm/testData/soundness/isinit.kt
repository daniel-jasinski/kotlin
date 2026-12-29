// K2: references to variables aren't supported yet
fun f(): Boolean { lateinit var x: String; return ::x.isInitialized }
