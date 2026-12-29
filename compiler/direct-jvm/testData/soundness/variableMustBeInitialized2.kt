// K2: variable 'a' must be initialized.
class C { val a: String; val n: Int
  init { listOf("").let { println(a); a = "x" }; n = 1 } }
