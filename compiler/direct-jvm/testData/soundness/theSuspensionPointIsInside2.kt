// K2: the 's' suspension point is inside a critical section.
import java.util.concurrent.locks.*
import kotlin.concurrent.*
suspend fun s() = Any()
suspend fun t(l: Lock) { l.withLock { run { s() } } }
