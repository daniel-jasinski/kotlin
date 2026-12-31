// K2: 'fun q(): Int' cannot be called in this context with an implicit receiver. Use an explicit receiver if necess
@DslMarker @Target(AnnotationTarget.TYPE, AnnotationTarget.CLASS) annotation class Dsl
class W { fun q() = 1 }
class Z { fun z() = 2 }
fun w(i: (@Dsl W).() -> Unit) = W().i()
fun z(i: (@Dsl Z).(Int) -> Unit) = Z().i(1)
fun f() { w { q(); z { z(); q() } } }
