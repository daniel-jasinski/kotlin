package forms.ga12
abstract class S { class C(val t: String); abstract fun f(c: C): Int }
fun g(b: (S.C) -> Int) = object : S() { override fun f(c: C): Int { val d: C = C("x"); return b(d) } }
