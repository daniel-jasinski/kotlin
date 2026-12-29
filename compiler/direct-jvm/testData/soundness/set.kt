// K2: '@set:' annotations can only be applied to mutable properties.
annotation class A
@set:A val x: Int = 1
