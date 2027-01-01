// WITH_STDLIB
open class Base {
    private fun secret(n: Long): String = "s$n"
    private val hidden = 7
    fun test(): String {
        check(this is Derived) { "no" }
        return secret(1) + own + hidden + run { secret(2) } + this.secret(3)
    }
    fun other(o: Base): String {
        if (o is Derived) return o.secret(4) + o.hidden + o.own
        return ""
    }
}
class Derived : Base() { val own = "own" }
fun arrays(): String {
    val a = Array::class
    val b: kotlin.reflect.KClass<Array<*>> = Array::class
    return "${a.java} ${b == a} ${Array::class.java.componentType} ${kotlin.Array::class.javaObjectType}"
}
fun box(): String {
    val s = Derived().test() + Base().other(Derived()) + arrays()
    return if (s == "s1own7s2s3s47ownclass [Ljava.lang.Object; true class java.lang.Object class [Ljava.lang.Object;") "OK" else s
}
