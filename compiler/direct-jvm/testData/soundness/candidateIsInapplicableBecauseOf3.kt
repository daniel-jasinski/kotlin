// K2: candidate 'fun Stream<out Any>.getOrN(): Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Stream<Any?>'.
import kotlin.jvm.optionals.getOrNull
fun f(o: Collection<*>) = o.stream().getOrN()
fun java.util.stream.Stream<out Any>.getOrN() = 1
