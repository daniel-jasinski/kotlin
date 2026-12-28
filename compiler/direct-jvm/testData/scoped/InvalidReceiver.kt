package sample.rejected
interface Target<T> {
    operator fun T.unaryPlus(): Int
}
fun Target<String>.wrong(x: List<String>): Int = +x
