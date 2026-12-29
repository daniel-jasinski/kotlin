// K2: property must be initialized or be abstract.
class C(k: Boolean) { val a: String
  init { val f = { a = "O" }; f() } }
