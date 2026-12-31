// K2: type argument is not within its bounds: type parameter 'A (of interface M<A : Any>)' must be subtype of 'Any'
interface M<A : Any>
typealias L = M<String?>
