// K2: 'private-in-class' type 'B.P' is accessed from 'public' inline declaration.
class B { private class P ; inline fun f(x: Any) = x is P }
