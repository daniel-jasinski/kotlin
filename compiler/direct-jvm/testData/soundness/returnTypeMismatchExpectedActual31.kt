// K2: return type mismatch: expected 'Int', actual 'T (of fun <S : Sy, T : OD<S>> res)'.
interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> res(t: T): Int = t
fun g(o: OD<*>) { val z: Int = res(o) }
fun <S : Sy, T : OD<S>> res2(t: T): T = t
fun g2(o: OD<*>) { val z: Int = res2(o) }
