// K2: unresolved reference 'length' on receiver of type 'Any?'.
fun f(a: Any?) { var x = a as? CharSequence; if (x != null) { a.length } }
