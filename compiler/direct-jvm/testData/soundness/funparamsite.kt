// K2: '@param:' annotations can only be applied to primary constructor parameters.
annotation class A
fun f(@param:A x: Int) = x
