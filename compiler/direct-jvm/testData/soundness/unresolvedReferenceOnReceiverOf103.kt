// K2: unresolved reference 'length' on receiver of type 'Any'.
fun t(a: Any) = when { false && a is String -> a.length; else -> 1 }
