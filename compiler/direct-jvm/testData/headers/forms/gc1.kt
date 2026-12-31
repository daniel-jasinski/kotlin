package forms.gc1
open class S { class C; open class D { class E } }
class C
fun f() = object : S() { val c: C = C(); fun g(): S.C = c }
