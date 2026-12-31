package forms.ev2
enum class Q { A }
val f: (String) -> Q = ::enumValueOf
fun g() = f("A")
