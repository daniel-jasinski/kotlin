// K2: 'fun g(): Int' is deprecated. x.
import kotlin.DeprecationLevel.ERROR
@Deprecated("x", level = ERROR) fun g() = 1
fun f() = g()
