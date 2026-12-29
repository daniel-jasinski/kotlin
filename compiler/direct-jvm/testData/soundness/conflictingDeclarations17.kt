// K2: conflicting declarations
enum class E { ok; val ok = 2 }
fun box() = if (E.ok.ok == 2) "OK" else "no"
