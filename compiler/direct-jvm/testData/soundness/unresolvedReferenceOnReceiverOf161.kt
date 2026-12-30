// K2: unresolved reference 'X' on receiver of type 'Int'.
enum class E { X }
annotation class A(val E: Int, val y: E = E.X)
