// FILE: a.kt
import C.genericFromSuper
import C.fromInterface
import C.fromClass
interface I<G> { fun <T> T.fromInterface(): T = this; fun genericFromSuper(g: G) = g }
open class BaseClass { val <T> T.fromClass: T get() = this }
object C: BaseClass(), I<String>
fun box(): String { if (9.fromInterface() != 9) return "9"; if ("10".fromClass != "10") return "10"; if (genericFromSuper("11") != "11") return "11"; return "OK" }
