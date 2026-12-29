// K2: variable 'prop' must be initialized.
class D { operator fun getValue(t: Any?, p: Any?) = "OK" }
class C { val a = this.prop; val prop by D() }
