// K2: return type mismatch: expected 'String', actual 'Any'.
fun u(x: Any?) {}
fun t(q: Boolean) { val r: () -> String = { when { q -> u(TODO()); else -> "" } } }
