package forms.nt7
sealed class T; class V(val e: Int); object Q : T()
fun f(v: T, w: V) = v == w || w == Q || Q == v
