// K2: one type argument expected for 'interface List<out E> : Collection<E>'.
import kotlin.reflect.typeOf
fun f() = typeOf<List>()
