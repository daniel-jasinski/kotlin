// K2: this declaration needs opt-in. Its usage must be marked with '@kotlin.concurrent.atomics.ExperimentalAtomicApi' or '@OptIn(kotlin.concurr...
import kotlin.concurrent.atomics.*
@OptIn(ExperimentalAtomicApi::class) val h = listOf(AtomicInt(1))
fun f() { println(h.size) }
