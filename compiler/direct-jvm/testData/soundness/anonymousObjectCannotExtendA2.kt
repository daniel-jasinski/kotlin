// K2: anonymous object cannot extend a sealed class.
sealed class S
fun f() { val x = object : S() {} }
