// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn @Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPEALIAS) annotation class M
open class C(val v: Int) { companion object { val w = 3 } }
@M typealias A = C
@OptIn(M::class) fun u(): A = A(1)
fun z() = u().v
