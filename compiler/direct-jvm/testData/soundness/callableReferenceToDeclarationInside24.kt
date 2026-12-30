// K2: callable reference to 'protected (in A)' declaration 'h' inside 'protected (in U)' inline declaration.
fun g(): Any = 1
class A {
protected fun h() = 1
inner class U {
protected inline fun u() { run { ::h } }
}
}
