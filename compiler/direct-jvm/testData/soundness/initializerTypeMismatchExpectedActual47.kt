// K2: initializer type mismatch: expected 'Int', actual 'CapturedType(*)'.
interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> res2(t: T, u: (T) -> S): S = u(t)
fun g2(o: OD<*>) { val z: Int = res2(o) { it.s } }
