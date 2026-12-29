// K2: argument type mismatch: actual type is '<root>.DeprecationLevel', but 'kotlin.DeprecationLevel' was expected.
enum class DeprecationLevel { ERROR }
@Deprecated("x", level = DeprecationLevel.ERROR) fun g() = 1
