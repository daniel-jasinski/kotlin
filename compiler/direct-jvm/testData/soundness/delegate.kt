// K2: '@delegate:' annotations can only be applied to delegated properties.
annotation class A
@delegate:A val x: Int = 1
