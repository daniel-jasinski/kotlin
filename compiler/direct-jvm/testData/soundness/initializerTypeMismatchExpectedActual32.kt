// K2: initializer type mismatch: expected 'C<Int?>', actual 'C<Int>'.
class C<T>(val a: T?)
typealias I = C<Int>
val z = I(null)
val y: C<Int?> = I(null)
