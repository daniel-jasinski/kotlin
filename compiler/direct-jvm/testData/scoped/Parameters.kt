package sample.scoped

class Box<T>(val v: T) {
    fun <T> id(x: T): T = x
}

fun shadow(b: Box<Any>) = b.id(42)
