// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal interface K
interface J<T>
class C { inline fun g() { object : J<K> {} } }
