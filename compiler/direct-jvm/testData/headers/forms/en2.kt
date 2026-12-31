package forms.en2
inline fun <reified T : Enum<T>> a() = enumValues<T>()
enum class E { A }
fun f() = a<E>()[0].name
