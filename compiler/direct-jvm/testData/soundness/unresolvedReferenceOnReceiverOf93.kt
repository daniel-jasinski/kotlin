// K2: unresolved reference 'b' on receiver of type 'String'.
fun box(a: (String) -> String) { val b: (String) -> String = a; "2".b() }
