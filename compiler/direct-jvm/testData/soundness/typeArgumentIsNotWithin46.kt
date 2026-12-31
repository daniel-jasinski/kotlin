// K2: type argument is not within its bounds: type parameter 'A (of class M<A : CharSequence>)' must be subtype of
open class M<A : CharSequence>
typealias L<S> = M<S>
class Z : L<Int>()
