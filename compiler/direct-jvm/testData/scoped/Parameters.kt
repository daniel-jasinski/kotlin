package sample.scoped

class Box<T>(val v: T) {
    fun <T> id(x: T): T = x
}

fun shadow(b: Box<Any>) = b.id(42)

class Bucket<A : Any> private constructor(val element: A, private val count: Int) {
    constructor(item: A) : this(item, 1)

    fun same(other: Any?) = element === other
    fun increment(): Bucket<A> = Bucket(element, Math.incrementExact(count))
    fun decrement(): Bucket<A>? = if (count == 1) null else Bucket(element, count - 1)
}

class Row<X : Any, Y : Any>(val first: X, val last: Y?)

class Entry<A : Any, B : Any> private constructor(val row: Row<A, B>?, val old: B?) {
    companion object {
        fun <P : Any, Q : Any> put(previous: Row<P, Q>?, first: P): Entry<P, Q> =
            Entry(Row(first, previous?.last), null)

        fun <P : Any, Q : Any> replace(previous: Row<P, Q>?, value: Q): Entry<P, Q> =
            if (previous == null) Entry(null, value)
            else Entry(Row(previous.first, value), previous.last)
    }
}
