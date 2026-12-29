// K2: variable 'x' must be initialized.
class C(k: Boolean) { val x: String; val w = x + "K"; init { x = "O" } }
