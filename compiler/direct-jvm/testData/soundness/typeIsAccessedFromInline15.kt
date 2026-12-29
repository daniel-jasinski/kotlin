// K2: 'internal' type 'K?' is accessed from 'public' inline declaration.
internal interface K
class C { inline fun g() { object { val k: K? = null } } }
