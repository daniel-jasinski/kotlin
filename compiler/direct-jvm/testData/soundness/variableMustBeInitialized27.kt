// K2: variable 'prop' must be initialized.
class D { operator fun getValue(t: Any?, p: Any?) = "OK" }
val a = run { prop }
val prop by D()
