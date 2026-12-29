// K2: variable 'a' must be initialized.
class I { operator fun invoke() = "x" }
fun a() = "y"
class C { val a: I; val n: String
  init { n = a(); a = I() } }
