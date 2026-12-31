package forms.chaosA
fun f(): (Int) -> Int = { mutableListOf<ByteArray>().run { while (true) this += ByteArray(1024 * 1024) }; it }
