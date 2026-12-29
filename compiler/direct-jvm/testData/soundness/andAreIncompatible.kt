// K2: '@ConsistentCopyVisibility' and '@ExposedCopyVisibility' are incompatible.
@ConsistentCopyVisibility @ExposedCopyVisibility data class D private constructor(val a: Int)
