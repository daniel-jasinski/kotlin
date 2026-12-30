package user

import library.*

class Leaf : Node<Leaf>() { override val self get() = this }
class Placed : Ranked<Placed, String> { override fun rank(other: Placed) = "placed" }
fun <E : Enum<E>> of(e: E): java.util.EnumSet<E> = java.util.EnumSet.of(e)
fun <T : Node<T>> deep(n: Node<T>) = n.self.self
