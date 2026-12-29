// K2: variable 'x' must be initialized.
class C(k: Boolean) { val x: () -> String; fun f() = w; val w = x(); init { x = { "" } } }
