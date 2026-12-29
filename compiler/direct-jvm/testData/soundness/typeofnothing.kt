// K2: cannot use 'Nothing' as reified type parameter.
import kotlin.reflect.typeOf
fun f() = typeOf<Nothing>()
