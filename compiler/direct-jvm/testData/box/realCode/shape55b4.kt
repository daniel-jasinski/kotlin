// FILE: SM.java
import kotlin.jvm.functions.*; import org.jetbrains.annotations.*;
public interface SM { <T> @NotNull NL<T> cl(@NotNull Function0<? extends T> f); }
// FILE: a.kt
interface NL<out T : Any> : () -> T
operator fun <T : Any> NL<T>.getValue(a: Any?, p: kotlin.reflect.KProperty<*>): T = invoke()
class Cv<out T>(val v: T); open class Nm
class C(val sm: SM) { val a: Map<Nm, Cv<*>> by sm.cl { mapOf(Nm() to Cv("x")) }
 val b: List<Nm> by sm.cl { listOf(Nm(), Nm()) } }
fun box() = "OK"
