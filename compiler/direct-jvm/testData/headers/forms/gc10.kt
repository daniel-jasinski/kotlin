package forms.gc10
open class S(x: Any) { class C }
fun f() = object : S(C()) { }
