// K2: argument type mismatch: actual type is 'F? & S (of fun <S> t)', but 'Any' was expected.
interface F
fun <K> dnn(k: K): K & Any = k!!
fun any(x: Any) {}
fun <S> t(x: S) { if (x is F?) any(dnn(x)) }
