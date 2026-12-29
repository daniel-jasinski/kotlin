// K2: 'operator' modifier is not applicable to function: must not be suspend.
class A { suspend operator fun getValue(a: Any?, b: Any?) = 1 }
fun f() { val x by A() }
