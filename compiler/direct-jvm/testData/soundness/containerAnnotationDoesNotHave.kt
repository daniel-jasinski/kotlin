// K2: container annotation '/B' does not have a default value for 'x'.
@java.lang.annotation.Repeatable(B::class) annotation class A
annotation class B(val value: Array<A>, val x: Int)
