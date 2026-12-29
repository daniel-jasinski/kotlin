// K2: only classes are allowed on the left-hand side of a class literal.
class A<T> { inner class I<X>; class N<X> }
val a = A<Int>.I<Int>::class
