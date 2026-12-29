// K2: unresolved reference 'length' on receiver of type 'Any'.
fun t(a: Any) { if (true || a !is String) { } else a.length }
