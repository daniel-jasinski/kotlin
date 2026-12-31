package forms.na20
sealed interface S { class A : S; class B : S }
fun r(s: S): Int { when (s) { is S.A -> return 1; is S.B -> return 2 } }
