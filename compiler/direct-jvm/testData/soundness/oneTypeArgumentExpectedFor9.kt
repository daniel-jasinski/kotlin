// K2: one type argument expected for 'class C<T> : Any'.
class C<T> { companion object { fun z() = 1 } }
typealias M = C<String>
val f = (M)::z
val g = C::z
