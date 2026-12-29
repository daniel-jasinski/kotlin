// A plain function also converts to a functional interface with a suspend method,
// so that the call never gets to the function further out.
fun interface SuspendRunnable { suspend fun run() }

object Outer {
    fun call(r: () -> Unit) = "outer"
    object Scope {
        fun call(r: SuspendRunnable) = "inner"
        fun pass(f: () -> Unit) = call(f)
    }
}

fun box(): String = if (Outer.Scope.pass { } == "inner") "OK" else "wrong overload"
