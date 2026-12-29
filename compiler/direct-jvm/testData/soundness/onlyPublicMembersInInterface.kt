// K2: only public members in interface companion objects can be annotated with '@JvmStatic'.
class C { object O { @JvmStatic fun f() = 1 } }
interface I { companion object { @JvmStatic private fun g() = 1; @JvmStatic fun f() = 1 } }
fun box() = if (C.O.f() + I.f() == 2) "OK" else "no"
