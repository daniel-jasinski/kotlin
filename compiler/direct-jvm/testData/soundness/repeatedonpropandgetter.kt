// K2: this annotation is not repeatable.
annotation class A
@get:A val x: Int @A get() = 1
