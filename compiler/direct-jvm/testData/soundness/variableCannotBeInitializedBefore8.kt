// K2: variable cannot be initialized before declaration.
class D { var x = ""; operator fun getValue(t: Any?, p: Any?) = "OK"; operator fun setValue(t: Any?, p: Any?, v: String) {} }
class C { init { prop = "" }; var prop by D() }
