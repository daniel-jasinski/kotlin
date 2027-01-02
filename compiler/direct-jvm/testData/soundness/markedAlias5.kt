// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn @Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPEALIAS) annotation class M
object Ob { const val K = 5 }
@M typealias O = Ob
fun u(): Int = O.K
