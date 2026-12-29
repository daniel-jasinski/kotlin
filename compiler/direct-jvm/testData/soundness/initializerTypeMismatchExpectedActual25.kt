// K2: initializer type mismatch: expected 'String', actual 'Any?'.
fun f(x: Any?) { var c = x; val r = c; if (c != null) r.hashCode(); c = "a"; val q: String = r }
