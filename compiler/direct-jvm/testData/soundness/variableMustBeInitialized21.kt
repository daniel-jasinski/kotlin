// K2: variable 'a' must be initialized.
object A { val b = A.a; val a by lazy { "OK" } }
