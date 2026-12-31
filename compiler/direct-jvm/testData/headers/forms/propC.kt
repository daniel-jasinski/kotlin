package forms.propC
interface K<out S>; interface FK<out S> : K<S>
val <S> K<S>.symbol: S get() = TODO()
@get:JvmName("q") val <S> FK<S>.symbol: S get() = TODO()
fun f(b: FK<Int>): Int = b.symbol
