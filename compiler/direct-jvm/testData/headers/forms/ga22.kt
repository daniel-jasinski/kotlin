package forms.ga22
fun <T : Any> Iterator<T>.a(): List<T> = b().toList()
fun <T : Any> Iterator<T>.b() = object : Iterable<T> { override fun iterator() = this@b }
