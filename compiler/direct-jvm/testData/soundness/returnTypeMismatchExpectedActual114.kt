// K2: return type mismatch: expected 'String', actual 'String?'.
class F(val message: String?)
fun h(f: java.util.stream.Stream<F>) = f.map(F::message)
fun i(f: java.util.Optional<F>) = f.map(F::message)
fun j(f: java.util.Optional<F>): String = f.map(F::message).orElse("")
