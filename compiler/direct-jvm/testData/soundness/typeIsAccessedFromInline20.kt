// K2: 'private-in-class' type 'B.P' is accessed from 'public' inline declaration.
class B { private open class P ; inline fun f() { object : P() {} } }
