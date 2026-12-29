// K2: the '<get-d>' invocation is part of an inline cycle.
inline val Int.d: Int get() = if (this > 0) (this - 1).d else 0
