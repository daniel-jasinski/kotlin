package forms.gc3
open class S { class C }
class T { class C; fun f() = object : S() { val c: C = C(); fun g(): S.C = c } }
