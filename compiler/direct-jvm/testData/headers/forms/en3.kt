package forms.en3
inline fun <reified T : Enum<T>> b(s: String) = enumValueOf<T>(s)
enum class E { A }
fun f() = b<E>("A")
