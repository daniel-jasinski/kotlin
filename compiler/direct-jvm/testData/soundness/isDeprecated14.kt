// K2: 'enum entry B: E' is deprecated.
enum class E { A, @Deprecated("", level = DeprecationLevel.ERROR) B }
fun f() = E.B
