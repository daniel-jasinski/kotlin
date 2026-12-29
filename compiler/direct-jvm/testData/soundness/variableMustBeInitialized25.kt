// K2: variable 'prop' must be initialized.
class D { var x = ""; operator fun getValue(t: Any?, p: Any?): D = this }
class C { val y = prop::x; val prop by D() }
