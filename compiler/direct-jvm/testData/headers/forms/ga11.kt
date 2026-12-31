package forms.ga11
abstract class S { class C(val t: String); abstract fun f(c: C): Int; open val z = 1 }
fun S(b: (S.C) -> Int) = object : S() { override fun f(c: C) = b(c) }
