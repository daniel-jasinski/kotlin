// K2: unresolved reference 'length' on receiver of type 'Any'.
fun t(a: Any) { while (false && a is String) a.length }
