// K2: platform declaration clash: The following declarations have the same JVM signature (getP(Ljava/util/List;)I)
// FILE: a.kt
interface A; interface B
val <T : A> List<T>.p get() = 1
val <T : B> List<T>.p get() = 2
