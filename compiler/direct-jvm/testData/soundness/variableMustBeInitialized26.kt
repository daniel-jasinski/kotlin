// K2: variable 'prop' must be initialized.
class D { var x = ""; operator fun getValue(t: Any?, p: Any?): D = this }
operator fun kotlin.reflect.KProperty0<String>.getValue(t: Any?, p: Any?): String = get()
class C { val y by prop::x; val prop by D() }
