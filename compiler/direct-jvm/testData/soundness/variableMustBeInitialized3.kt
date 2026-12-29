// K2: variable 'a' must be initialized.
class C { val a: () -> String; val n: String
  init { n = a(); a = { "" } } }
