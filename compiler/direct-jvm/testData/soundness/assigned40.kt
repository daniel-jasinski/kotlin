// K2: unresolved reference 'length' on receiver of type 'Any'.
fun box(): String { var x: Any = "a"; if (x is String) { while (run { x = 1; false }) { }; return x.length.toString() }; return "" }
