// WITH_STDLIB
open class Base {
    private fun both() = "base"
    private val p = "basep"
    fun b(d: Base) = if (d is Derived) d.both() + d.p else ""
    fun c() = if (this is Derived) both() + p + this.both() + this.p else ""
    fun d(d: Derived) = d.both()
    private fun over(a: Any) = "any"
    fun e() = if (this is Derived) over("") else ""
    fun f(d: Derived) = d.p
}
class Derived : Base() { fun both() = "derived"; val p = "derivedp"; fun over(s: String) = "string" }
fun box(): String { val d = Derived(); 
    val all = Base().b(d) + " " + d.c() + " " + d.d(d) + " " + d.e() + " " + d.f(d)
    return if (all == "derivedderivedp derivedderivedpderivedderivedp derived string derivedp") "OK" else all
}
