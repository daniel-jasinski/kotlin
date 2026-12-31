// K2: initializer type mismatch: expected 'Key<Number>', actual 'Key<Nothing>'.
class Tok<T>
class Key<A>(val t: Tok<in A>)
fun q(k: Tok<out Number>) { val a: Key<Number> = Key(k) }
