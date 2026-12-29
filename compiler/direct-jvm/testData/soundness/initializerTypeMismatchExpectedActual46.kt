// K2: initializer type mismatch: expected 'Int', actual 'List<OD<CapturedType(*)>>'.
interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> res2(t: T): List<T> = listOf(t)
fun g2(o: OD<*>) { val z: Int = res2(o) }
