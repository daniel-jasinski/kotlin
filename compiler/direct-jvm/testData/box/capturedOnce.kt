// WITH_STDLIB
class Inv<T>(var v: T)
fun <T> get(i: Inv<T>): T = i.v
fun <T> set(i: Inv<T>, t: T) { i.v = t }
fun <T> first(l: List<T>): T = l[0]
fun <T : Any> same(i: Inv<T>): Inv<T> = i

fun box(): String {
    val a: List<Inv<*>> = listOf(Inv("O"))
    val b: List<Inv<in Int>> = listOf(Inv<Any>("x"))
    val c: Inv<Inv<*>> = Inv(Inv("K"))
    val d: List<Inv<out CharSequence>> = listOf(Inv("ab"))
    set(first(b), 3)
    set(b.first(), 4)
    return if (get(first(b)) == 4 && same(d.first()).v.length == 2) "${get(a.first())}${get(get(c))}" else "fail"
}
