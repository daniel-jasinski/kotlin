// K2: unresolved reference 'length' on receiver of type 'Any'.
fun f(a: Any) { var x = a is String; if (x) { a.length } }
