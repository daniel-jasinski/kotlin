// K2: unresolved reference 'c' on receiver of type 'Int'.
object O { const val c = 1 }
annotation class A(val O: Int, val y: Int = O.c)
