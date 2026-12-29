// K2: unresolved reference 'length' on receiver of type 'Any?'.
fun f(x: Any?) { var c = x; val r = c; c = "a"; r.length }
