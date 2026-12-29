// K2: 'enum class C : Enum<C>' is deprecated.
@Deprecated("", level = DeprecationLevel.ERROR) enum class C { X }
fun f() = C.valueOf("X").name
