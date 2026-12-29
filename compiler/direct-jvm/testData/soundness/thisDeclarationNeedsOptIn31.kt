// K2: this declaration needs opt-in. Its usage must be marked with '@kotlin.ExperimentalStdlibApi' or '@OptIn(kotlin.ExperimentalStdlibApi::cla...
@ExperimentalStdlibApi class C
fun f() = try { 1 } catch (e: E) { 2 }
@ExperimentalStdlibApi class E : Throwable()
