// K2: unresolved reference 'x' on receiver of type 'String'.
class C(val x: String) { fun f(rhs: Any): String { if (rhs is C) { val r = rhs as String; return r.x }; return "" } }
