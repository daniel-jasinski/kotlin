// K2: initializer type mismatch: expected 'suspend () -> Unit', actual 'KFunction<Unit>'.
import kotlin.reflect.*
suspend fun s() {}
fun f() { val g: KFunction<Unit> = ::s; val h: KCallable<Unit> = ::s; val i: suspend () -> Unit = g }
