package forms.rp12
class A { val a = 1 }
class C { val a = A().a; val c = with(A()) { a } }
