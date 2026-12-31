// K2: Unexpected tokens (use ';' to separate expressions on the same line).
inline fun <T> `x y`(crossinline a: () -> T) = object : I<T> { override fun g() = a() }
inline fun <T> `x()y`(crossinline a: () -> T): () -> T = { a() }
interface I<T> { fun g(): T }
fun `a b`(l: List<Int>) { `x y` { 1 }; `x y` { object { } }; println(`x()y` { 2 }); val s = l.asSequence().map { it }.sortedBy { it }; l.sortedBy { -it }.map(::println); fun `loc al`(x: Int) = l.map { it + x }; `loc al`(1); fun `loc()al`(x: Int) = l.map { it + x }; `loc()al`(1) }
fun `a()b`(l: List<Int>) { `x y` { 1 }; `x y` { object { } }; println(`x()y` { 2 }); val r = Runnable { println(l) }; val s: Any = { l }; `loc al`(r); println(s); fun qX() {} }
fun `loc al`(x: Runnable) {}
val `p q` = { 1 }
class `Q()` { val `p q` = { 1 }; val r = { this }
 init { run { println({ 2 }) } }
 fun `a()b`(l: List<Int>) { val r = Runnable { println(l) }; println({ this }) }
 companion object { val q = { 3 } } }
