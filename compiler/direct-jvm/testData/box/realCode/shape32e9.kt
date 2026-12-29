// FILE: a.kt
import O.f
import O.p
open class S { fun f(x: Int) = "O"; val p = "K" }
object O : S()
fun box() = (::f)(1) + (::p)()
