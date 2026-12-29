// K2: 'fun x(): Unit' is deprecated.
import kotlin.DeprecationLevel.ERROR
@Deprecated("", level = ERROR) fun x() {}
fun f() = x()
