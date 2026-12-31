open class A {
    open fun f(vararg x: String) = "A" + x.size
    open fun g(x: Array<out String>) = "A" + x.size
    open fun h(vararg x: Int) = x.sum()
}

class B : A() {
    override fun f(x: Array<out String>) = "B" + x.joinToString("")
    override fun g(vararg x: String) = "B" + x.joinToString("")
    override fun h(x: IntArray) = -x.sum()
}

interface I { fun <T> all(vararg x: T): List<T> }
class C : I { override fun <T> all(x: Array<out T>): List<T> = x.toList().reversed() }

interface Both { fun f(vararg x: String): String }
class D : A(), Both { override fun f(vararg x: String) = "D" + super.f(*x) }

// The type of a property as it is being found is nothing that its own delegate can call.
fun opts(x: Int) = "opts $x"
class Later(val n: Int) { val opts by lazy(LazyThreadSafetyMode.NONE) { opts(n) } }

fun box(): String {
    val b = B()
    val a: A = b
    if (b.f(arrayOf("x", "y")) != "Bxy" || a.f("x", "z") != "Bxz") return "array for vararg"
    if (b.g("x", "y") != "Bxy" || a.g(arrayOf("q")) != "Bq") return "vararg for array"
    if (b.h(intArrayOf(1, 2)) != -3 || a.h(3, 4) != -7) return "primitives"
    if (C().all(arrayOf(1, 2)) != listOf(2, 1) || (C() as I).all("a", "b") != listOf("b", "a")) return "generic"
    if (D().f("a", "b") != "DA2" || (D() as Both).f() != "DA0") return "both"
    if (Later(3).opts != "opts 3") return "delegate"
    return "OK"
}
