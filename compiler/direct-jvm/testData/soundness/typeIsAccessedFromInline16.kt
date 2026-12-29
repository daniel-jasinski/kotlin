// K2: 'internal' type 'E' is accessed from 'public' inline declaration.
internal interface K
class C { inline fun g(x: Any) { try { } catch (e: E) { } } }
internal class E : Exception()
