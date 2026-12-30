// K2: callable reference to 'protected (in Companion)' declaration 'h' inside 'protected (in U)' inline declaration.
fun g(): Any = 1
class U {
companion object {
protected fun h() = 1
}
protected inline fun u() { run { ::h } }
}
