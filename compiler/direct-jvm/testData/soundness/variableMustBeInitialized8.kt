// K2: variable 'x' must be initialized.
class C(k: Boolean) { val x: String; fun f() = w; val w = x.let { it + "K" }; init { if (k) { x = "O" } else x = "F" } }
