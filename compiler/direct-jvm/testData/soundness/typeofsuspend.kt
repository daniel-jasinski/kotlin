// K2: suspend functional types are not supported in 'typeOf'.
import kotlin.reflect.typeOf
fun f() = typeOf<suspend () -> Unit>()
