// K2: conflicting declarations
// FILE: a.kt
interface A; interface B
val <T : A> T.p get() = 1
val <T : A> T.p get() = 2
