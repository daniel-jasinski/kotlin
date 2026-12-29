// K2: argument type mismatch: actual type is 'String', but 'Int?' was expected.
class C<T>(val a: T?)
typealias I = C<Int>
class D : C2<Int>(1)
open class C2<T>(val a: T)
typealias I2 = C2<Int>
class E : I2(1)
val z = I("a")
