// K2: this declaration needs opt-in. Its usage must be marked with '@kotlin.ExperimentalStdlibApi' or '@OptIn(kotlin.ExperimentalStdlibApi::cla...
import kotlin.ExperimentalStdlibApi as X
@X fun g() = 1
@OptIn(X::class) fun h() = g()
fun f() = g()
