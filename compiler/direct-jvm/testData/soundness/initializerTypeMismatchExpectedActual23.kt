// K2: initializer type mismatch: expected 'Optional<Any>', actual 'Optional<Any?>!'.
import java.util.Optional
fun g(o: Collection<*>) = o.stream().findFirst()
fun f(o: Collection<*>) { val x: java.util.Optional<Any> = o.stream().findFirst() }
