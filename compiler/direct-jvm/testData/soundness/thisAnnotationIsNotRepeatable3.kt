// K2: this annotation is not repeatable.
annotation class R(val s: String)
@R("a") @R("b") class X
