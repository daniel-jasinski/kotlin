// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal interface K
class C { inline fun g(x: Any) { K::class } }
